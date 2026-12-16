
package com.okf;

public class GlobalChatResponseDTO {

    private String answer;
    private String status;
    private String sourceMarkdownName;
    private String sourceTitle;

    public GlobalChatResponseDTO(
            String answer,
            String status,
            String sourceMarkdownName,
            String sourceTitle) {
        this.answer = answer;
        this.status = status;
        this.sourceMarkdownName = sourceMarkdownName;
        this.sourceTitle = sourceTitle;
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

    public String getSourceTitle() {
        return sourceTitle;
    }
}
