
package com.okf;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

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

            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Could not generate an answer. Check that Ollama and the OKF knowledge index are available.",
                    e
            );
        }
    }
}
