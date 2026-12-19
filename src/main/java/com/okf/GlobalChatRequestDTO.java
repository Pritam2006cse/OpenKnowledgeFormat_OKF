
package com.okf;

import java.util.List;

public class GlobalChatRequestDTO {

    private String message;
    private List<ChatMessageDTO> history;

    public GlobalChatRequestDTO() {
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public List<ChatMessageDTO> getHistory() {
        return history;
    }

    public void setHistory(List<ChatMessageDTO> history) {
        this.history = history;
    }
}
