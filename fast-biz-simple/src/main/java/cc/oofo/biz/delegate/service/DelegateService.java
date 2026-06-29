package cc.oofo.biz.delegate.service;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

import cc.oofo.biz.delegate.entity.Delegate;
import cc.oofo.biz.delegate.entity.DelegateItem;
import cc.oofo.biz.delegate.entity.dto.DelegateActionDto;
import cc.oofo.biz.delegate.entity.dto.DelegateCompleteDto;
import cc.oofo.biz.delegate.entity.dto.DelegateCreateDto;
import cc.oofo.biz.delegate.entity.dto.DelegateUpdateDto;
import cc.oofo.biz.delegate.entity.query.DelegateQuery;
import cc.oofo.biz.delegate.mapper.DelegateItemMapper;
import cc.oofo.biz.meter.entity.Meter;
import cc.oofo.biz.meter.mapper.MeterMapper;
import cc.oofo.biz.meter.service.MeterInfoResolver;
import cc.oofo.biz.org.service.OrgNameResolver;
import cc.oofo.utils.context.AuditContextHolder;
import cc.oofo.framework.core.service.BaseService;
import cc.oofo.framework.exception.BizException;
import lombok.RequiredArgsConstructor;

/**
 * 检定委托 Service(含 B6 完检流程状态机)
 *
 * <p>合并单表模型下,老 D↔J 镜像复制退化为单表状态流转:
 * 受理(accepted)→ 收货核对(received)→ 派岗(assigned)→ 完检(completed)。
 * 完检"三写一同步":① 写明细 ② 反写 biz_meter ③(老 D 侧明细已并表,省)④ ECQS/明德/包检道出站=E5 stub。
 *
 * @author jlqj 重构
 */
@Service
@Transactional
@RequiredArgsConstructor
public class DelegateService extends BaseService<Delegate> {

    private final DelegateItemMapper delegateItemMapper;
    private final MeterMapper meterMapper;
    private final cc.oofo.biz.ecqs.EcqsSyncService ecqsSyncService;
    private final OrgNameResolver orgNameResolver;
    private final MeterInfoResolver meterInfoResolver;

    /** 委托单状态(dict:delegate_status) */
    private static final String S_ACCEPTED = "accepted";
    private static final String S_ASSIGNED = "assigned";
    private static final String S_COMPLETED = "completed";
    private static final String S_RETURNED = "returned";
    /** 明细状态(dict:delegate_detail_status) */
    private static final String D_ACCEPTED = "accepted";
    private static final String D_RETURNED = "returned";
    private static final String D_COMPLETED = "completed";
    /** 收货核对(dict:receive_status) */
    private static final String R_RECEIVED = "received";

    /** 菜单状态分组 → order_status 集合(检校委托/委托处理 的 4 个二级菜单) */
    private static final Map<String, List<String>> STATUS_GROUPS = Map.of(
            "new", List.of("created"),
            "processing", List.of("sent", "received", "accepted", "assigned"),
            "finished", List.of("completed", "paid", "picked_up"),
            "returned", List.of("returned"));

    public Page<Delegate> page(DelegateQuery query) {
        QueryWrapper<Delegate> qw = query.getQueryWrapper();
        List<String> statuses = query.getStatusGroup() == null ? null
                : STATUS_GROUPS.get(query.getStatusGroup());
        if (statuses != null) {
            qw.in("order_status", statuses);
        }
        Page<Delegate> p = page(query.getMPPage(), qw);
        enrichOrgNames(p.getRecords());
        return p;
    }

    /** 列表 join 机构名(委托单位 / 检定单位) */
    private void enrichOrgNames(List<Delegate> records) {
        if (CollectionUtils.isEmpty(records)) {
            return;
        }
        List<String> ids = new ArrayList<>();
        records.forEach(d -> {
            ids.add(d.getClientOrgId());
            ids.add(d.getVeriOrgId());
        });
        Map<String, String> names = orgNameResolver.namesByIds(ids);
        records.forEach(d -> {
            d.setClientOrgName(names.get(d.getClientOrgId()));
            d.setVeriOrgName(names.get(d.getVeriOrgId()));
        });
    }

    /** 使用单位发送委托单:created → sent */
    public void send(String id) {
        Delegate d = mustGet(id);
        if (!"created".equals(d.getOrderStatus())) {
            throw new BizException("仅新委托单可发送");
        }
        update(new UpdateWrapper<Delegate>().set("order_status", "sent").eq("id", id));
    }

    /**
     * 可委托器具筛选(新建委托单选器具):本机构 + 在用 + 未被占用(quote=0)+ 到期模式。
     * mode:overdue 逾期未检(valid_date<今) / expiring 即将到期(今~今+days) / any 任意。
     */
    public Page<Meter> selectableMeters(String orgId, String mode, Integer days, long page, long pageSize) {
        // orgId 缺省取当前登录机构(使用单位选自身器具);显式传入时以传入为准(兼容旧调用)
        String effectiveOrgId = StringUtils.hasText(orgId) ? orgId : currentOrgId();
        QueryWrapper<Meter> qw = new QueryWrapper<Meter>()
                .eq("org_id", effectiveOrgId).eq("trans_status", "in_use").eq("quote", 0);
        Date now = new Date();
        if ("overdue".equals(mode)) {
            qw.isNotNull("valid_date").lt("valid_date", now);
        } else if ("expiring".equals(mode)) {
            int d = (days == null || days <= 0) ? 30 : days;
            Date end = new Date(now.getTime() + (long) d * 24 * 3600 * 1000);
            qw.isNotNull("valid_date").ge("valid_date", now).le("valid_date", end);
        }
        return meterMapper.selectPage(new Page<>(page <= 0 ? 1 : page, pageSize <= 0 ? 20 : pageSize), qw);
    }

    /** 新建委托单(created)+ 建器具明细 + 标记器具被占用(quote=1) */
    public String create(DelegateCreateDto dto) {
        if (dto.getMeterIds() == null || dto.getMeterIds().isEmpty()) {
            throw new BizException("请选择委托器具");
        }
        if (!StringUtils.hasText(dto.getVeriOrgId())) {
            throw new BizException("请选择检定机构");
        }
        Delegate d = new Delegate();
        // 复刻老表单字段:同名字段整体拷贝(veriOrgId/depNumber/orderType/checkType/inspeLocation/
        // 各是否·方式/联系人邮箱地址电话手机号/邮编/备注),日期与登录机构单独处理
        org.springframework.beans.BeanUtils.copyProperties(dto, d, "planSendTime", "reqCpltTime", "clientOrgId");
        Date planTime = parseDate(dto.getPlanSendTime());
        Date reqTime = parseDate(dto.getReqCpltTime());
        if (planTime != null && reqTime != null && planTime.after(reqTime)) {
            throw new BizException("预计送出时间不能比要求检出时间晚");
        }
        d.setPlanSendTime(planTime);
        d.setReqCpltTime(reqTime);
        d.setOrderNo(genOrderNo());
        // 委托单位固定取当前登录机构(对齐 apply,避免前端伪造越权;前端无需再传 clientOrgId)
        d.setClientOrgId(currentOrgId());
        d.setOrderStatus("created");
        save(d);
        for (String mid : dto.getMeterIds()) {
            DelegateItem item = new DelegateItem();
            item.setDelegateId(d.getId());
            item.setMeterId(mid);
            delegateItemMapper.insert(item);
        }
        // 标记器具被委托单占用,防重复委托
        meterMapper.update(null, new UpdateWrapper<Meter>().set("quote", 1).in("id", dto.getMeterIds()));
        return d.getId();
    }

    /** 委托单号:D + yyMMddHHmmss + 2位随机 */
    private String genOrderNo() {
        return "D" + new SimpleDateFormat("yyMMddHHmmss").format(new Date())
                + String.format("%02d", new Random().nextInt(100));
    }

    public Delegate detail(String id) {
        return mustGet(id);
    }

    /** 按委托单查明细(器具明细列表;C7:join 器具名称/型号/出厂编号) */
    public List<DelegateItem> items(String delegateId) {
        List<DelegateItem> list = delegateItemMapper.selectList(
                new QueryWrapper<DelegateItem>().eq("delegate_id", delegateId));
        enrichMeterInfo(list);
        return list;
    }

    /** 明细 join 器具信息(名称/型号/出厂编号),走 MeterInfoResolver 绕 F1 */
    private void enrichMeterInfo(List<DelegateItem> items) {
        if (CollectionUtils.isEmpty(items)) {
            return;
        }
        Map<String, Meter> meters = meterInfoResolver.infoByIds(
                items.stream().map(DelegateItem::getMeterId).collect(Collectors.toList()));
        items.forEach(it -> {
            Meter m = meters.get(it.getMeterId());
            if (m != null) {
                it.setMeterName(m.getName());
                it.setMeterModel(m.getModel());
                it.setMeterFacCode(m.getFacCode());
            }
        });
    }

    public void del(String id) {
        mustGet(id);
        removeById(id);
    }

    /** 当前登录用户所属机构(对齐 apply;新建委托/选器具默认归属本机构) */
    private String currentOrgId() {
        String userId = AuditContextHolder.getUserIdOrDefault(null);
        if (!StringUtils.hasText(userId)) {
            throw new BizException("未登录");
        }
        String orgId = meterMapper.selectUserOrgId(userId);
        if (!StringUtils.hasText(orgId)) {
            throw new BizException("当前用户未关联机构");
        }
        return orgId;
    }

    /** 解析前端日期(yyyy-MM-dd;空返回 null) */
    private Date parseDate(String s) {
        if (!StringUtils.hasText(s)) {
            return null;
        }
        String v = s.trim();
        if (v.length() > 10) {
            v = v.substring(0, 10);
        }
        try {
            return new SimpleDateFormat("yyyy-MM-dd").parse(v);
        } catch (java.text.ParseException e) {
            throw new BizException("日期格式不正确:" + s);
        }
    }

    // ==================== 阶段3 操作栏(新委托单) ====================

    /** 编辑委托单 header(仅 created 状态) */
    public void update(DelegateUpdateDto dto) {
        Delegate d = mustGet(dto.getId());
        if (!"created".equals(d.getOrderStatus())) {
            throw new BizException("仅新委托单可编辑");
        }
        update(new UpdateWrapper<Delegate>().eq("id", dto.getId())
                .set("veri_org_id", dto.getVeriOrgId())
                .set("check_type", dto.getCheckType())
                .set("inspe_location", dto.getInspeLocation())
                .set("remarks", dto.getRemarks()));
    }

    /** 克隆委托单:复制主表 header + 明细 → 新单(created),占用器具(quote=1) */
    public String cloneDelegate(String id) {
        Delegate src = mustGet(id);
        Delegate d = new Delegate();
        d.setOrderNo(genOrderNo());
        d.setClientOrgId(src.getClientOrgId());
        d.setVeriOrgId(src.getVeriOrgId());
        d.setCheckType(src.getCheckType());
        d.setInspeLocation(src.getInspeLocation());
        d.setRemarks(src.getRemarks());
        d.setOrderStatus("created");
        save(d);
        List<String> meterIds = new ArrayList<>();
        for (DelegateItem it : items(id)) {
            DelegateItem ni = new DelegateItem();
            ni.setDelegateId(d.getId());
            ni.setMeterId(it.getMeterId());
            delegateItemMapper.insert(ni);
            if (it.getMeterId() != null) {
                meterIds.add(it.getMeterId());
            }
        }
        if (!meterIds.isEmpty()) {
            meterMapper.update(null, new UpdateWrapper<Meter>().set("quote", 1).in("id", meterIds));
        }
        return d.getId();
    }

    /** 移除委托单中的器具明细(仅 created):删明细 + 释放器具占用(quote=0) */
    public void removeItems(String id, List<String> meterIds) {
        Delegate d = mustGet(id);
        if (!"created".equals(d.getOrderStatus())) {
            throw new BizException("仅新委托单可移除器具");
        }
        if (CollectionUtils.isEmpty(meterIds)) {
            throw new BizException("请选择要移除的器具");
        }
        delegateItemMapper.delete(new QueryWrapper<DelegateItem>()
                .eq("delegate_id", id).in("meter_id", meterIds));
        meterMapper.update(null, new UpdateWrapper<Meter>().set("quote", 0).in("id", meterIds));
    }

    // ==================== B6 完检流程 ====================

    /**
     * 受理:选中明细(或全部)→ detail_status=accepted,写检校开始日期;主表→accepted。
     */
    public void accept(String id, DelegateActionDto dto) {
        Delegate d = mustGet(id);
        UpdateWrapper<DelegateItem> uw = new UpdateWrapper<DelegateItem>()
                .eq("delegate_id", id)
                .set("detail_status", D_ACCEPTED)
                .set("cali_start_date", new Date());
        applyMeterFilter(uw, dto);
        delegateItemMapper.update(null, uw);

        d.setOrderStatus(S_ACCEPTED);
        d.setAcceptTime(new Date());
        updateById(d);
    }

    /**
     * 退回:选中明细(或全部)→ detail_status=returned;释放器具占用(quote=0);主表→returned。
     */
    public void refuse(String id, DelegateActionDto dto) {
        Delegate d = mustGet(id);
        // 释放被占用器具
        List<String> meterIds = resolveMeterIds(id, dto);
        if (!CollectionUtils.isEmpty(meterIds)) {
            meterMapper.update(null, new UpdateWrapper<Meter>()
                    .in("id", meterIds).set("quote", 0));
        }
        UpdateWrapper<DelegateItem> uw = new UpdateWrapper<DelegateItem>()
                .eq("delegate_id", id).set("detail_status", D_RETURNED);
        applyMeterFilter(uw, dto);
        delegateItemMapper.update(null, uw);

        d.setOrderStatus(S_RETURNED);
        d.setRefuseReason(dto == null ? null : dto.getReason());
        updateById(d);
    }

    /**
     * 收货核对:选中明细(或全部)→ receive_status=received,记核对人/时间。
     */
    public void receive(String id, DelegateActionDto dto) {
        mustGet(id);
        UpdateWrapper<DelegateItem> uw = new UpdateWrapper<DelegateItem>()
                .eq("delegate_id", id)
                .set("receive_status", R_RECEIVED)
                // TODO 记核对人:待框架提供取当前登录用户工具(或 rbac 全量灌入后)再补 received_man
                .set("received_time", new Date());
        applyMeterFilter(uw, dto);
        delegateItemMapper.update(null, uw);
    }

    /**
     * 派岗/外发:主表→assigned,写派岗时间。
     * TODO(E5):外发明德(MD)/包检道(BJD)出站同步,待客户确认 token 后实现,当前仅状态流转。
     */
    public void assign(String id) {
        Delegate d = mustGet(id);
        d.setOrderStatus(S_ASSIGNED);
        d.setSendTime(new Date());
        updateById(d);
    }

    /**
     * 完检(批量):事务内逐器具 ① 写明细(detail_status=completed/结论/证书) ② 反写 biz_meter
     * (last_veri_org_id/veri_org_id/certi_no/valid_date/confm_conclusion/quote=0);
     * 全部完检后整单判定→ completed。防重复完检。
     * <p>④ E-CQS 出站完检上报(老 wherefrom=3)=E5,本地落库后调 EcqsSyncService 钩子;
     * 默认禁用(jlqj.ecqs.enabled=false)为 no-op,不阻塞内部流转(见 doc06)。
     */
    public void complete(String id, DelegateCompleteDto dto) {
        Delegate d = mustGet(id);
        if (dto == null || CollectionUtils.isEmpty(dto.getItems())) {
            throw new BizException("完检明细不能为空");
        }
        Date now = new Date();
        for (DelegateCompleteDto.CompleteItem it : dto.getItems()) {
            if (it.getMeterId() == null) {
                continue;
            }
            DelegateItem item = delegateItemMapper.selectOne(new QueryWrapper<DelegateItem>()
                    .eq("delegate_id", id).eq("meter_id", it.getMeterId()).last("limit 1"));
            if (item == null) {
                throw new BizException("委托单不含该器具,无法完检:" + it.getMeterId());
            }
            if (D_COMPLETED.equals(item.getDetailStatus())) {
                throw new BizException("该器具已完检,请勿重复操作:" + it.getMeterId());
            }
            // ① 写明细
            delegateItemMapper.update(null, new UpdateWrapper<DelegateItem>()
                    .eq("delegate_id", id).eq("meter_id", it.getMeterId())
                    .set("detail_status", D_COMPLETED)
                    .set("cali_cplt_date", it.getCaliCpltDate() == null ? now : it.getCaliCpltDate())
                    .set("valid_date", it.getValidDate())
                    .set("certi_no", it.getCertiNo())
                    .set("confm_conclusion", it.getConfmConclusion())
                    .set("cali_rst_text", it.getCaliRstText())
                    .set("tester", it.getTester())
                    .set("checker", it.getChecker())
                    .set("confm_man", it.getConfmMan()));
            // ② 反写 biz_meter
            Meter meter = meterMapper.selectById(it.getMeterId());
            if (meter != null) {
                meter.setLastVeriOrgId(meter.getVeriOrgId());
                meter.setVeriOrgId(d.getVeriOrgId());
                meter.setCertiNo(it.getCertiNo());
                meter.setValidDate(it.getValidDate());
                meter.setConfmConclusion(it.getConfmConclusion());
                meter.setQuote(false);
                meterMapper.updateById(meter);
            }
        }
        // 整单完检判定:无剩余 accepted 明细 → 主表 completed
        Long remaining = delegateItemMapper.selectCount(new QueryWrapper<DelegateItem>()
                .eq("delegate_id", id).eq("detail_status", D_ACCEPTED));
        if (remaining != null && remaining == 0L) {
            d.setOrderStatus(S_COMPLETED);
            d.setCpltTime(now);
            updateById(d);
        }
        // ④ E-CQS 出站完检上报(默认禁用为 no-op;启用后按 where_from 触发口径上报)
        ecqsSyncService.reportCompletion(d,
                dto.getItems().stream().map(DelegateCompleteDto.CompleteItem::getMeterId).toList());
    }

    // ==================== 私有工具 ====================

    private Delegate mustGet(String id) {
        Delegate d = getById(id);
        if (d == null) {
            throw new BizException("委托单不存在");
        }
        return d;
    }

    /** 把 meterIds 过滤条件应用到明细更新 wrapper(为空则作用于全单明细) */
    private void applyMeterFilter(UpdateWrapper<DelegateItem> uw, DelegateActionDto dto) {
        if (dto != null && !CollectionUtils.isEmpty(dto.getMeterIds())) {
            uw.in("meter_id", dto.getMeterIds());
        }
    }

    /** 解析受影响器具ID:dto 指定则用之,否则取该单全部明细的 meter_id */
    private List<String> resolveMeterIds(String id, DelegateActionDto dto) {
        if (dto != null && !CollectionUtils.isEmpty(dto.getMeterIds())) {
            return dto.getMeterIds();
        }
        return delegateItemMapper.selectObjs(new QueryWrapper<DelegateItem>()
                .select("meter_id").eq("delegate_id", id))
                .stream().filter(o -> o != null).map(Object::toString).toList();
    }

}
