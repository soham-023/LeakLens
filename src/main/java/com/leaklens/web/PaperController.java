package com.leaklens.web;

import com.leaklens.service.LeakLensService;
import com.leaklens.web.Dtos.PaperSummary;
import com.leaklens.web.Dtos.RegisterPaperRequest;
import com.leaklens.web.Dtos.RegisterPaperResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Exam-body side: register a sealed paper as fingerprints. */
@RestController
@RequestMapping("/api/papers")
public class PaperController {

    private final LeakLensService service;

    public PaperController(LeakLensService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public RegisterPaperResponse register(@Valid @RequestBody RegisterPaperRequest request) {
        return service.register(request);
    }

    @GetMapping
    public List<PaperSummary> list(@RequestParam(required = false) String examBody) {
        return service.papers(examBody);
    }

    @GetMapping("/{paperId}")
    public PaperSummary get(@PathVariable String paperId) {
        return service.paper(paperId);
    }
}
