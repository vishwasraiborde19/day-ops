package com.dayops.app;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import org.yaml.snakeyaml.Yaml;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Keeps api-contract/openapi.yaml honest: every endpoint the backend serves is in the contract, and every
 * operation in the contract is served. The UI is generated from the contract, so drift here breaks the UI.
 */
@SpringBootTest
class ApiContractTest {

    private static final String BASE = "/api/v1";
    private static final Path SPEC = Path.of("..", "..", "api-contract", "openapi.yaml");

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    RequestMappingHandlerMapping mappings;

    @Test
    void theContractAndTheControllersDescribeTheSameEndpoints() throws IOException {
        assertThat(specOperations()).isNotEmpty().isEqualTo(servedOperations());
    }

    @SuppressWarnings("unchecked")
    private Set<String> specOperations() throws IOException {
        Map<String, Object> spec;
        try (InputStream in = Files.newInputStream(SPEC)) {
            spec = new Yaml().load(in);
        }
        Set<String> operations = new TreeSet<>();
        ((Map<String, Object>) spec.get("paths")).forEach((path, item) ->
                ((Map<String, Object>) item).keySet().stream()
                        .filter(key -> Set.of("get", "post", "put", "delete", "patch").contains(key))
                        .forEach(method -> operations.add(method.toUpperCase() + " " + normalise(path))));
        return operations;
    }

    private Set<String> servedOperations() {
        Set<String> operations = new TreeSet<>();
        for (RequestMappingInfo info : mappings.getHandlerMethods().keySet()) {
            if (info.getPathPatternsCondition() == null) {
                continue;
            }
            info.getPathPatternsCondition().getPatternValues().stream()
                    .filter(pattern -> pattern.startsWith(BASE + "/"))
                    .forEach(pattern -> info.getMethodsCondition().getMethods()
                            .forEach(method -> operations.add(method.name() + " " + normalise(pattern.substring(BASE.length())))));
        }
        return operations;
    }

    /** Path variable names may differ between the spec and the code; only the shape matters. */
    private static String normalise(String path) {
        return path.replaceAll("\\{[^/}]+}", "{}");
    }
}
