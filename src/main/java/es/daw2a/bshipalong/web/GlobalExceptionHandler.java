package es.daw2a.bshipalong.web;

import es.daw2a.bshipalong.domain.exceptions.GameNotFoundException;
import es.daw2a.bshipalong.dto.ErrorPayload;
import es.daw2a.bshipalong.domain.exceptions.ShipNotFoundException;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpMediaTypeNotAcceptableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.server.ResponseStatusException;

@RestControllerAdvice
public class GlobalExceptionHandler {
    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ErrorPayload> status(ResponseStatusException ex) {
        if (ex.getStatusCode().value() == 413) {
            return ResponseEntity.status(413).body(new ErrorPayload("PAYLOAD_TOO_LARGE", "Avatar is too large"));
        }
        return ResponseEntity.status(ex.getStatusCode())
                .body(new ErrorPayload("AVATAR_ERROR", "Invalid avatar request"));
    }
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ErrorPayload> uploadTooLarge(MaxUploadSizeExceededException ex) {
        return ResponseEntity.status(413).body(new ErrorPayload("PAYLOAD_TOO_LARGE", "Avatar is too large"));
    }

    @ExceptionHandler(MissingServletRequestPartException.class)
    public ResponseEntity<ErrorPayload> missingPart(MissingServletRequestPartException ex) {
        return ResponseEntity.badRequest().body(new ErrorPayload("BAD_REQUEST", "Avatar part is required"));
    }
    @ExceptionHandler(GameNotFoundException.class)
    public ResponseEntity<ErrorPayload> missing(GameNotFoundException ex) {
        return ResponseEntity.status(404).body(new ErrorPayload("NOT_FOUND", ex.getMessage()));
    }
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ErrorPayload> badRequest(IllegalArgumentException ex) {
        return ResponseEntity.badRequest().body(new ErrorPayload("BAD_REQUEST", ex.getMessage()));
    }
    // La falta de autorización es distinta de un conflicto de estado de la partida.
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ErrorPayload> forbidden(AccessDeniedException ex) {
        return ResponseEntity.status(403).body(new ErrorPayload("FORBIDDEN", ex.getMessage()));
    }
    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<ErrorPayload> conflict(IllegalStateException ex) {
        return ResponseEntity.status(409).body(new ErrorPayload("CONFLICT", ex.getMessage()));
    }
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorPayload> validation(MethodArgumentNotValidException ex) {
        String message = ex.getBindingResult().getAllErrors().getFirst().getDefaultMessage();
        return ResponseEntity.badRequest().body(new ErrorPayload("VALIDATION_ERROR", message));
    }
    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class})
    public ResponseEntity<ErrorPayload> malformed(Exception ex) {
        return ResponseEntity.badRequest()
                .body(new ErrorPayload("BAD_REQUEST", "Malformed request input"));
    }
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ErrorPayload> method(HttpRequestMethodNotSupportedException ex) {
        return ResponseEntity.status(405).headers(ex.getHeaders())
                .body(new ErrorPayload("METHOD_NOT_ALLOWED", "HTTP method not supported"));
    }
    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ErrorPayload> unsupported(HttpMediaTypeNotSupportedException ex) {
        return ResponseEntity.status(415)
                .body(new ErrorPayload("UNSUPPORTED_MEDIA_TYPE", "Unsupported request content type"));
    }
    @ExceptionHandler(HttpMediaTypeNotAcceptableException.class)
    public ResponseEntity<Void> notAcceptable(HttpMediaTypeNotAcceptableException ex) {
        return ResponseEntity.status(406).build();
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorPayload> unexpected(Exception ex) {
        return ResponseEntity.internalServerError()
                .body(new ErrorPayload("INTERNAL_ERROR", "Unexpected error"));
    }

    @ExceptionHandler(ShipNotFoundException.class)
    public ResponseEntity<ErrorPayload> missingShip(ShipNotFoundException ex) {
        return ResponseEntity.status(404).body(new ErrorPayload("NOT_FOUND", ex.getMessage()));
    }

    @ExceptionHandler(es.daw2a.bshipalong.domain.exceptions.UserNotFoundException.class)
    public ResponseEntity<ErrorPayload> missingUser(
            es.daw2a.bshipalong.domain.exceptions.UserNotFoundException ex) {
        return ResponseEntity.status(404).body(new ErrorPayload("NOT_FOUND", ex.getMessage()));
    }

}
