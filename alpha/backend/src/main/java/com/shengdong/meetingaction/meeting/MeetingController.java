package com.shengdong.meetingaction.meeting;

import com.shengdong.meetingaction.common.PageResponse;
import com.shengdong.meetingaction.security.AuthContext;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/meetings")
@Validated
public class MeetingController {
    private final MeetingService meetingService;

    public MeetingController(MeetingService meetingService) {
        this.meetingService = meetingService;
    }

    @PostMapping
    public ResponseEntity<MeetingDtos.MeetingCreateResponse> create(
            @Valid @RequestBody MeetingDtos.MeetingCreateRequest request) {
        MeetingService.CreateOutcome outcome = meetingService.create(request, AuthContext.require());
        HttpStatus status = outcome.replayed() ? HttpStatus.OK : HttpStatus.CREATED;
        return ResponseEntity.status(status).body(outcome.response());
    }

    @GetMapping
    public PageResponse<MeetingDtos.MeetingListItem> list(
            @RequestParam(defaultValue = "1") @Min(1) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size,
            @RequestParam(required = false) String status) {
        return meetingService.list(AuthContext.require(), page, size, status);
    }

    @GetMapping("/{id}")
    public MeetingDtos.MeetingDetail detail(@PathVariable Long id) {
        return meetingService.detail(id, AuthContext.require());
    }
}
