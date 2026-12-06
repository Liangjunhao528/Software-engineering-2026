package com.shengdong.meetingaction.agent;

import com.shengdong.meetingaction.security.AuthContext;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/meetings/{id}")
public class AgentController {
    private final AgentService agentService;

    public AgentController(AgentService agentService) {
        this.agentService = agentService;
    }

    @PostMapping("/process")
    public ResponseEntity<AgentDtos.ProcessResponse> process(@PathVariable Long id) {
        return ResponseEntity.status(HttpStatus.ACCEPTED)
                .body(agentService.start(id, AuthContext.require()));
    }

    @PostMapping("/retry")
    public ResponseEntity<AgentDtos.ProcessResponse> retry(@PathVariable Long id) {
        return ResponseEntity.status(HttpStatus.ACCEPTED)
                .body(agentService.start(id, AuthContext.require()));
    }

    @GetMapping("/progress")
    public AgentDtos.ProgressResponse progress(@PathVariable Long id) {
        return agentService.progress(id, AuthContext.require());
    }
}
