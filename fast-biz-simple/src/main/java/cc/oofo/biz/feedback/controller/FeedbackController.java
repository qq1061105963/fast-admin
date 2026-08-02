package cc.oofo.biz.feedback.controller;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import cc.oofo.biz.feedback.entity.FeedbackMessageVo;
import cc.oofo.biz.feedback.entity.FeedbackReplyDto;
import cc.oofo.biz.feedback.entity.FeedbackSendDto;
import cc.oofo.biz.feedback.entity.FeedbackSenderVo;
import cc.oofo.biz.feedback.service.FeedbackService;
import cc.oofo.framework.web.response.Rs;
import lombok.RequiredArgsConstructor;

/** 意见反馈接口。 */
@RestController
@RequiredArgsConstructor
@RequestMapping(path = "/biz/feedback")
public class FeedbackController {

    private final FeedbackService feedbackService;

    @GetMapping(path = "/thread")
    public Rs<List<FeedbackMessageVo>> myThread() {
        return Rs.ok(feedbackService.myThread());
    }

    @GetMapping(path = "/senders")
    public Rs<List<FeedbackSenderVo>> senders() {
        return Rs.ok(feedbackService.senders());
    }

    @GetMapping(path = "/thread/{customerOrgId}")
    public Rs<List<FeedbackMessageVo>> customerThread(@PathVariable String customerOrgId) {
        return Rs.ok(feedbackService.customerThread(customerOrgId));
    }

    @PostMapping
    public Rs<Void> send(@RequestBody FeedbackSendDto dto) {
        feedbackService.send(dto);
        return Rs.ok();
    }

    @PostMapping(path = "/{customerOrgId}/reply")
    public Rs<Void> reply(@PathVariable String customerOrgId, @RequestBody FeedbackReplyDto dto) {
        feedbackService.reply(customerOrgId, dto);
        return Rs.ok();
    }

    @PostMapping(path = "/read/{peerOrgId}")
    public Rs<Void> markRead(@PathVariable String peerOrgId) {
        feedbackService.markRead(peerOrgId);
        return Rs.ok();
    }
}
