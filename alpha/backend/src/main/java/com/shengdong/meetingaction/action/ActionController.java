package com.shengdong.meetingaction.action;

import com.shengdong.meetingaction.security.AuthContext;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class ActionController {
    private final ActionService actionService;

    public ActionController(ActionService actionService) {
        this.actionService = actionService;
    }

    @GetMapping("/meetings/{id}/actions")
    public ActionDtos.ActionListResponse list(@PathVariable Long id) {
        return actionService.list(id, AuthContext.require());
    }

    @PatchMapping("/actions/{id}")
    public ActionDtos.ActionView patch(@PathVariable Long id,
                                       @Valid @RequestBody ActionDtos.ActionPatchRequest request) {
        return actionService.patch(id, request, AuthContext.require());
    }

    @PostMapping("/actions/batch-confirm")
    public ActionDtos.BatchConfirmResponse batchConfirm(
            @Valid @RequestBody ActionDtos.BatchConfirmRequest request) {
        return actionService.batchConfirm(request, AuthContext.require());
    }
}
