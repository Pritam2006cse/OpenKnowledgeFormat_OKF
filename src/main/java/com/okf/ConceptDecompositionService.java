
package com.okf;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.TimeUnit;

@Service
public class ConceptDecompositionService {

    private final ObjectMapper objectMapper = new ObjectMapper();

    public ProcessedDocument processPdf(Path pdfPath) throws Exception {

        if (pdfPath == null || !Files.isRegularFile(pdfPath)) {
            throw new IOException("PDF file does not exist: " + pdfPath);
        }

        Path projectRoot = Path.of("").toAbsolutePath().normalize();
        Path processorDirectory = projectRoot.resolve("DocumentProcessor");
        Path script = processorDirectory.resolve("main.py");

        if (!Files.isRegularFile(script)) {
            throw new IOException(
                    "DocumentProcessor script not found: " + script
            );
        }

        Path outputJson = Files.createTempFile(
                "okf-concepts-", ".json"
        );

        Path processLog = Files.createTempFile(
                "okf-processor-", ".log"
        );

        try {
            String python = findPythonExecutable();

            ProcessBuilder builder = new ProcessBuilder(
                    python,
                    script.toString(),
                    pdfPath.toAbsolutePath().toString(),
                    outputJson.toAbsolutePath().toString()
            );

            builder.directory(projectRoot.toFile());
            // Windows would otherwise write the log in a legacy encoding,
            // which fails on many symbols and cannot be read back as UTF-8.
            builder.environment().put("PYTHONUTF8", "1");
            builder.redirectErrorStream(true);
            builder.redirectOutput(processLog.toFile());

            System.out.println(
                    "Starting DocumentProcessor: " + script
            );

            System.out.println(
                    "Python executable: " + python
            );

            Process process = builder.start();

            boolean completed = process.waitFor(
                    15, TimeUnit.MINUTES
            );

            if (!completed) {
                process.destroyForcibly();

                throw new IOException(
                        "Document processing timed out after 15 minutes."
                );
            }

            String log = Files.readString(
                    processLog,
                    StandardCharsets.UTF_8
            );

            System.out.println(
                    "DocumentProcessor output:\n" + log
            );

            if (process.exitValue() != 0) {
                throw new IOException(
                        "DocumentProcessor failed:\n" + log
                );
            }

            if (!Files.isRegularFile(outputJson)
                    || Files.size(outputJson) == 0) {

                throw new IOException(
                        "DocumentProcessor did not produce JSON output."
                );
            }

            ProcessorResponse response = objectMapper.readValue(
                    outputJson.toFile(),
                    ProcessorResponse.class
            );

            if (response.concepts() == null
                    || response.concepts().isEmpty()) {

                throw new IOException(
                        "DocumentProcessor returned no concepts."
                );
            }

            return new ProcessedDocument(
                    response.markdown(),
                    response.concepts()
            );

        } finally {
            Files.deleteIfExists(outputJson);
            Files.deleteIfExists(processLog);
        }
    }

    private String findPythonExecutable() throws IOException {

        String configured = System.getenv("OKF_PYTHON");

        if (configured != null && !configured.isBlank()) {

            Path configuredPath = Path.of(configured);

            if (Files.isRegularFile(configuredPath)) {
                return configuredPath.toAbsolutePath().toString();
            }

            throw new IOException(
                    "OKF_PYTHON does not point to a valid Python executable: "
                            + configured
            );
        }

        // Uses globally installed Python from Windows PATH.
        return "python";
    }

    public record ConceptNote(
            String resource,
            String title,
            String description,
            List<String> tags,
            String content,
            String source_file,
            String publication_date,
            String date_basis
    ) {}

    public record ProcessedDocument(
            String markdown,
            List<ConceptNote> concepts
    ) {}

    private record ProcessorResponse(
            String markdown,
            String source_file,
            String publication_date,
            String date_basis,
            List<ConceptNote> concepts
    ) {}
}
