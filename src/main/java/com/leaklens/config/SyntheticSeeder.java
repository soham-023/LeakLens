package com.leaklens.config;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.leaklens.persistence.FingerprintRepository;
import com.leaklens.service.LeakLensService;
import com.leaklens.web.Dtos.RegisterPaperRequest;
import com.leaklens.web.Dtos.RegisterPaperResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/** Registers the bundled SYNTHETIC sample paper on first start so the API is demo-able immediately. */
@Component
public class SyntheticSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(SyntheticSeeder.class);

    private final LeakLensService service;
    private final FingerprintRepository repository;
    private final LeakLensProperties props;
    private final ObjectMapper mapper;

    public SyntheticSeeder(LeakLensService service, FingerprintRepository repository, LeakLensProperties props,
                           ObjectMapper mapper) {
        this.service = service;
        this.repository = repository;
        this.props = props;
        this.mapper = mapper;
    }

    @Override
    public void run(ApplicationArguments args) throws Exception {
        if (!props.seedSynthetic() || repository.countPapers() > 0) {
            return;
        }
        RegisterPaperRequest req = loadSamplePaper(mapper);
        RegisterPaperResponse res = service.register(req);
        log.info("Seeded SYNTHETIC sample paper {} ({} questions, fingerprints only)", res.paperId(), res.questionCount());
    }

    public static RegisterPaperRequest loadSamplePaper(ObjectMapper mapper) throws Exception {
        try (InputStream in = SyntheticSeeder.class.getResourceAsStream("/synthetic/sample-paper.json")) {
            JsonNode n = mapper.readTree(in);
            List<String> qs = new ArrayList<>();
            n.get("questions").forEach(q -> qs.add(q.asText()));
            return new RegisterPaperRequest(n.get("examBody").asText(), n.get("title").asText(), qs,
                    n.get("minMatches").asInt());
        }
    }
}
