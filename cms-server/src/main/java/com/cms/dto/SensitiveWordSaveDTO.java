package com.cms.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 敏感词新增/编辑请求 */
public class SensitiveWordSaveDTO {

    @NotBlank(message = "敏感词不能为空")
    @Size(max = 100, message = "敏感词长度不能超过 100")
    private String word;

    @Size(max = 50, message = "替换词长度不能超过 50")
    private String replaceWord;

    /** 1启用 0停用 */
    private Integer status;

    public String getWord() {
        return word;
    }

    public void setWord(String word) {
        this.word = word;
    }

    public String getReplaceWord() {
        return replaceWord;
    }

    public void setReplaceWord(String replaceWord) {
        this.replaceWord = replaceWord;
    }

    public Integer getStatus() {
        return status;
    }

    public void setStatus(Integer status) {
        this.status = status;
    }
}
