package com.shengdong.meetingaction.minutes;

import com.shengdong.meetingaction.security.AuthContext;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/meetings/{id}")
public class MinutesController {
    private final MinutesService minutesService;

    public MinutesController(MinutesService minutesService) {
        this.minutesService = minutesService;
    }

    @GetMapping("/minutes")
    public MinutesDtos.MinutesResponse minutes(@PathVariable Long id) {
        return minutesService.minutes(id, AuthContext.require());
    }

    @GetMapping("/transcript")
    public MinutesDtos.TranscriptResponse transcript(@PathVariable Long id) {
        return minutesService.transcript(id, AuthContext.require());
    }
}
