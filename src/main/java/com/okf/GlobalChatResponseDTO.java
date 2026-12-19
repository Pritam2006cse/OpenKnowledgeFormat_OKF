
package com.okf;

public class GlobalChatResponseDTO {

    private String answer;
    private String status;
    private String sourceMarkdownName;
    private String sourceTitle;
    private String mode;

    public GlobalChatResponseDTO(
            String answer,
            String status,
            String sourceMarkdownName,
            String sourceTitle,
            String mode) {
        this.answer = answer;
        this.status = status;
        this.sourceMarkdownName = sourceMarkdownName;
        this.sourceTitle = sourceTitle;
        this.mode = mode;
    }

    public String getAnswer() {
        return answer;
    }

    public String getStatus() {
        return status;
    }

    public String getSourceMarkdownName() {
        return sourceMarkdownName;
    }

    // KNOWLEDGE, APP_HELP or LIBRARY_OVERVIEW
    public String getMode() {
        return mode;
    }

    public String getSourceTitle() {
        return sourceTitle;
    }
}
