
package com.kchada.KchadaApp.common;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;

import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.Instant;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log =
            LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(ApiException.class)
    public ResponseEntity<ApiError> handleApiException(
            ApiException exception) {

        HttpStatus status = exception.getStatus();

        if (status.is5xxServerError()) {

            log.error(
                    "Error de API: {}",
                    exception.getMessage(),
                    exception
            );

        } else {

            log.warn(
                    "Solicitud rechazada: {} - {}",
                    status.value(),
                    exception.getMessage()
            );
        }

        return ResponseEntity.status(status).body(
                new ApiError(
                        status.value(),
                        status.getReasonPhrase(),
                        exception.getMessage(),
                        Instant.now()
                )
        );
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiError> handleValidation(
            MethodArgumentNotValidException exception) {

        String message = exception.getBindingResult()
                .getFieldErrors()
                .stream()
                .findFirst()
                .map(error -> error.getDefaultMessage())
                .orElse("Datos inválidos");

        log.warn(
                "Error de validación: {}",
                message
        );

        return ResponseEntity.badRequest().body(
                new ApiError(
                        400,
                        "Bad Request",
                        message,
                        Instant.now()
                )
        );
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiError> handleInvalidJson(
            HttpMessageNotReadableException exception) {

        log.warn(
                "Se recibió una solicitud con JSON inválido"
        );

        return ResponseEntity.badRequest().body(
                new ApiError(
                        400,
                        "Bad Request",
                        "El contenido JSON no es válido",
                        Instant.now()
                )
        );
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiError> handleUnexpected(
            Exception exception) {

        log.error(
                "Error interno no controlado en KchadaApp",
                exception
        );

        return ResponseEntity.status(
                HttpStatus.INTERNAL_SERVER_ERROR
        ).body(
                new ApiError(
                        500,
                        "Internal Server Error",
                        "Ocurrió un error interno",
                        Instant.now()
                )
        );
    }
}