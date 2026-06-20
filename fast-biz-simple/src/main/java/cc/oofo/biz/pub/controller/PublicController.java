package cc.oofo.biz.pub.controller;

import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import cc.oofo.biz.pub.entity.vo.PublicMeterVo;
import cc.oofo.biz.pub.service.PublicService;
import cc.oofo.framework.web.response.Rs;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;

/**
 * 公众查询 Controller(免登录 /public/**,已在 application-auth.yml exclude-patterns 放行)。
 * 决策"公开+限流+脱敏":脱敏=只返回 PublicMeterVo;限流=Redis 固定窗口(每IP每分钟30次)。
 *
 * @author jlqj 重构
 */
@RestController
@RequiredArgsConstructor
@RequestMapping(path = "/public")
public class PublicController {

    private final PublicService publicService;

    /** 扫码/输码查器具检定信息(免登录,脱敏,限流) */
    @GetMapping(path = "/meter")
    public Rs<PublicMeterVo> meter(@RequestParam String code, HttpServletRequest request) {
        return Rs.ok(publicService.queryMeter(code, clientIp(request)));
    }

    /** 取客户端 IP(优先 X-Forwarded-For,兼容反向代理) */
    private String clientIp(HttpServletRequest request) {
        String ip = request.getHeader("X-Forwarded-For");
        if (StringUtils.hasText(ip) && !"unknown".equalsIgnoreCase(ip)) {
            return ip.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }

}
