package com.shengdong.meetingaction.export;

import com.shengdong.meetingaction.security.AuthContext;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/meetings/{id}")
public class ExportController {
    private final ExportService exportService;

    public ExportController(ExportService exportService) {
        this.exportService = exportService;
    }

    @PostMapping("/export")
    public ExportDtos.ExportResponse export(@PathVariable Long id,
                                            @Valid @RequestBody ExportDtos.ExportRequest request) {
        return exportService.export(id, request, AuthContext.require());
    }
}
