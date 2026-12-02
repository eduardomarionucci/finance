package com.ifpr.backend.exceptions;

import java.time.LocalDateTime;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ResponseError {
    private int status;
    private String message;
    private LocalDateTime timestamp;
    public String getError() { return org.springframework.http.HttpStatus.valueOf(status).getReasonPhrase(); }
}
