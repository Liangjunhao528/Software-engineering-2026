package com.shengdong.meetingaction.question;

import com.shengdong.meetingaction.security.AuthContext;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class QuestionController {
    private final QuestionService questionService;

    public QuestionController(QuestionService questionService) {
        this.questionService = questionService;
    }

    @GetMapping("/meetings/{id}/questions")
    public QuestionDtos.QuestionListResponse list(@PathVariable Long id) {
        return questionService.list(id, AuthContext.require());
    }

    @PostMapping("/questions/{id}/answer")
    public QuestionDtos.AnswerResponse answer(@PathVariable Long id,
                                              @Valid @RequestBody QuestionDtos.AnswerRequest request) {
        return questionService.answer(id, request, AuthContext.require());
    }

    @PostMapping("/questions/{id}/skip")
    public QuestionDtos.SkipResponse skip(@PathVariable Long id) {
        return questionService.skip(id, AuthContext.require());
    }
}
