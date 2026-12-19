
package com.okf;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.net.ConnectException;
import java.net.http.HttpConnectTimeoutException;
import java.net.http.HttpTimeoutException;

@RestController
@RequestMapping("/api")
@CrossOrigin(origins = "http://localhost:8081")
public class GlobalChatController {

    private final GlobalChatService globalChatService;

    public GlobalChatController(GlobalChatService globalChatService) {
        this.globalChatService = globalChatService;
    }

    @PostMapping("/chat/global")
    public GlobalChatResponseDTO globalChat(
            @RequestBody GlobalChatRequestDTO request) {

        if (request == null ||
                request.getMessage() == null ||
                request.getMessage().isBlank()) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "A message is required."
            );
        }

        try {
            return globalChatService.chat(request);

        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    e.getMessage(),
                    e
            );

        } catch (Exception e) {
            e.printStackTrace();

            throw failure(e);
        }
    }

    // Turns the underlying cause into a message the user can act on.
    static ResponseStatusException failure(Exception e) {
        for (Throwable cause = e; cause != null; cause = cause.getCause()) {
            if (cause instanceof HttpConnectTimeoutException || cause instanceof ConnectException) {
                return new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                        "Ollama is not reachable at localhost:11434. Start Ollama and try again.", e);
            }
            if (cause instanceof HttpTimeoutException) {
                return new ResponseStatusException(HttpStatus.GATEWAY_TIMEOUT,
                        "The local AI model took too long to respond. The first request after "
                                + "starting Ollama can be slow, so try again.", e);
            }
        }
        return new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                "Could not generate an answer. Check the backend log for details.", e);
    }
}
