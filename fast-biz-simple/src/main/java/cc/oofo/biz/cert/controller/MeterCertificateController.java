package cc.oofo.biz.cert.controller;

import java.util.List;

import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import cc.oofo.biz.cert.entity.MeterCertificate;
import cc.oofo.biz.cert.entity.dto.MeterCertificateSaveDto;
import cc.oofo.biz.cert.entity.query.MeterCertificateQuery;
import cc.oofo.biz.cert.service.MeterCertificateService;
import cc.oofo.framework.web.response.Ps;
import cc.oofo.framework.web.response.Rs;
import lombok.RequiredArgsConstructor;

/**
 * 器具证书 Controller(由老 t_meter_certificate 迁移;列表+按器具查;
 * 物理文件下载依赖 E1 老文件搬运,届时改走 sys_file)
 *
 * @author jlqj 重构
 */
@RestController
@RequiredArgsConstructor
@RequestMapping(path = "/biz/cert")
public class MeterCertificateController {

    private final MeterCertificateService certService;

    /** 分页查询(返回 {items,total}) */
    @GetMapping
    public Ps<MeterCertificate> page(MeterCertificateQuery query) {
        return Ps.ok(certService.page(query));
    }

    /** 某器具的证书列表(器具详情页证书 tab) */
    @GetMapping(path = "/by-meter/{meterId}")
    public Rs<List<MeterCertificate>> byMeter(@PathVariable String meterId) {
        return Rs.ok(certService.listByMeter(meterId));
    }

    /** 新增证书记录(前端先 POST /system/file/upload 拿 fileId,再调本接口) */
    @PostMapping
    public Rs<Void> add(@RequestBody MeterCertificateSaveDto dto) {
        certService.add(dto);
        return Rs.ok();
    }

    @DeleteMapping(path = "/{id}")
    public Rs<Void> del(@PathVariable String id) {
        certService.del(id);
        return Rs.ok();
    }

}
