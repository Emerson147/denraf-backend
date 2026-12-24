package com.emersondev.infrastructure.web.controller;

import com.emersondev.domain.exception.ClienteNotFoundException;
import com.emersondev.domain.exception.EmailYaRegistradoException;
import com.emersondev.domain.exception.GastoNotFoundException;
import com.emersondev.domain.exception.ProductoNotFoundException;
import com.emersondev.domain.exception.StockInsuficienteException;
import com.emersondev.domain.exception.UsuarioNotFoundException;
import com.emersondev.domain.exception.VarianteNotFoundException;
import com.emersondev.domain.exception.VentaNotFoundException;
import jakarta.persistence.OptimisticLockException;
import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.mapping.PropertyReferenceException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

  @ExceptionHandler({
          ProductoNotFoundException.class,
          VarianteNotFoundException.class,
          VentaNotFoundException.class,
          ClienteNotFoundException.class,
          GastoNotFoundException.class,
          UsuarioNotFoundException.class
  })
  public ResponseEntity<Map<String, Object>> handleResourceNotFound(RuntimeException ex) {
    log.warn("Recurso no encontrado: {}", ex.getMessage());
    return ResponseEntity.status(HttpStatus.NOT_FOUND)
            .body(buildError(HttpStatus.NOT_FOUND, ex.getMessage()));
  }

  @ExceptionHandler(NoResourceFoundException.class)
  public ResponseEntity<Map<String, Object>> handleNoResourceFound(NoResourceFoundException ex) {
    log.warn("Ruta no encontrada: {}", ex.getResourcePath());
    return ResponseEntity.status(HttpStatus.NOT_FOUND)
            .body(buildError(HttpStatus.NOT_FOUND, "Recurso o ruta no encontrada"));
  }

  @ExceptionHandler(BadCredentialsException.class)
  public ResponseEntity<Map<String, Object>> handleBadCredentials(BadCredentialsException ex) {
    log.warn("Intento de autenticacion fallido");
    return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
            .body(buildError(HttpStatus.UNAUTHORIZED, "Credenciales invalidas"));
  }

  @ExceptionHandler(DisabledException.class)
  public ResponseEntity<Map<String, Object>> handleDisabled(DisabledException ex) {
    log.warn("Intento de acceso con cuenta inhabilitada");
    return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
            .body(buildError(HttpStatus.UNAUTHORIZED, "La cuenta de usuario esta inhabilitada"));
  }

  @ExceptionHandler(AuthenticationException.class)
  public ResponseEntity<Map<String, Object>> handleAuthentication(AuthenticationException ex) {
    log.warn("Error de autenticacion: {}", ex.getMessage());
    return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
            .body(buildError(HttpStatus.UNAUTHORIZED, "No autenticado"));
  }

  @ExceptionHandler(AccessDeniedException.class)
  public ResponseEntity<Map<String, Object>> handleAccessDenied(AccessDeniedException ex) {
    log.warn("Acceso denegado: {}", ex.getMessage());
    return ResponseEntity.status(HttpStatus.FORBIDDEN)
            .body(buildError(HttpStatus.FORBIDDEN, "No tienes permisos para realizar esta accion"));
  }

  @ExceptionHandler(EmailYaRegistradoException.class)
  public ResponseEntity<Map<String, Object>> handleEmailYaRegistrado(EmailYaRegistradoException ex) {
    log.warn("Conflicto de email: {}", ex.getMessage());
    return ResponseEntity.status(HttpStatus.CONFLICT)
            .body(buildError(HttpStatus.CONFLICT, ex.getMessage()));
  }

  @ExceptionHandler({OptimisticLockingFailureException.class, OptimisticLockException.class})
  public ResponseEntity<Map<String, Object>> handleOptimisticLock(Exception ex) {
    log.warn("Conflicto de concurrencia optimista: {}", ex.getMessage());
    return ResponseEntity.status(HttpStatus.CONFLICT)
            .body(buildError(HttpStatus.CONFLICT,
                    "El registro fue modificado por otra operacion. Intenta nuevamente."));
  }

  @ExceptionHandler(DataIntegrityViolationException.class)
  public ResponseEntity<Map<String, Object>> handleDataIntegrity(DataIntegrityViolationException ex) {
    log.warn("Violacion de integridad de datos: {}", ex.getMostSpecificCause().getMessage());
    return ResponseEntity.status(HttpStatus.CONFLICT)
            .body(buildError(HttpStatus.CONFLICT,
                    "Conflicto de integridad de datos o valor duplicado"));
  }

  @ExceptionHandler(IllegalStateException.class)
  public ResponseEntity<Map<String, Object>> handleIllegalState(IllegalStateException ex) {
    log.warn("Operacion invalida para el estado actual: {}", ex.getMessage());
    return ResponseEntity.status(HttpStatus.CONFLICT)
            .body(buildError(HttpStatus.CONFLICT, ex.getMessage()));
  }

  @ExceptionHandler(StockInsuficienteException.class)
  public ResponseEntity<Map<String, Object>> handleStockInsuficiente(StockInsuficienteException ex) {
    log.warn("Stock insuficiente: {}", ex.getMessage());
    return ResponseEntity.status(HttpStatus.BAD_REQUEST)
            .body(buildError(HttpStatus.BAD_REQUEST, ex.getMessage()));
  }

  @ExceptionHandler(MethodArgumentNotValidException.class)
  public ResponseEntity<Map<String, Object>> handleValidacion(MethodArgumentNotValidException ex) {
    Map<String, String> errores = new LinkedHashMap<>();
    ex.getBindingResult().getFieldErrors().forEach(error ->
            errores.merge(
                    error.getField(),
                    error.getDefaultMessage() != null ? error.getDefaultMessage() : "Valor invalido",
                    (existing, incoming) -> existing + "; " + incoming));
    ex.getBindingResult().getGlobalErrors().forEach(error ->
            errores.merge(
                    error.getObjectName(),
                    error.getDefaultMessage() != null ? error.getDefaultMessage() : "Solicitud invalida",
                    (existing, incoming) -> existing + "; " + incoming));

    log.warn("Error de validacion: {}", errores);

    Map<String, Object> response = buildError(HttpStatus.BAD_REQUEST, "Error de validacion");
    response.put("errores", errores);
    return ResponseEntity.badRequest().body(response);
  }

  @ExceptionHandler(ConstraintViolationException.class)
  public ResponseEntity<Map<String, Object>> handleConstraintViolation(
          ConstraintViolationException ex) {
    Map<String, String> errores = new LinkedHashMap<>();
    ex.getConstraintViolations().forEach(v ->
            errores.merge(
                    v.getPropertyPath().toString(),
                    v.getMessage(),
                    (existing, incoming) -> existing + "; " + incoming));

    log.warn("Violacion de restricciones: {}", errores);
    Map<String, Object> response = buildError(HttpStatus.BAD_REQUEST, "Error de validacion");
    response.put("errores", errores);
    return ResponseEntity.badRequest().body(response);
  }

  @ExceptionHandler({
          HttpMessageNotReadableException.class,
          MethodArgumentTypeMismatchException.class,
          MissingServletRequestParameterException.class,
          PropertyReferenceException.class,
          IllegalArgumentException.class
  })
  public ResponseEntity<Map<String, Object>> handleBadRequest(Exception ex) {
    log.warn("Solicitud invalida: {}", ex.getMessage());
    String message = ex instanceof IllegalArgumentException
            ? ex.getMessage()
            : "Solicitud invalida o parametros mal formados";
    return ResponseEntity.status(HttpStatus.BAD_REQUEST)
            .body(buildError(HttpStatus.BAD_REQUEST, message));
  }

  @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
  public ResponseEntity<Map<String, Object>> handleMethodNotSupported(
          HttpRequestMethodNotSupportedException ex) {
    log.warn("Metodo HTTP no soportado: {}", ex.getMethod());
    return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED)
            .body(buildError(HttpStatus.METHOD_NOT_ALLOWED, "Metodo HTTP no permitido"));
  }

  @ExceptionHandler(Exception.class)
  public ResponseEntity<Map<String, Object>> handleGeneral(Exception ex) {
    log.error("Error inesperado: {}", ex.getMessage(), ex);
    return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
            .body(buildError(HttpStatus.INTERNAL_SERVER_ERROR, "Error interno del servidor"));
  }

  private Map<String, Object> buildError(HttpStatus status, String message) {
    Map<String, Object> error = new LinkedHashMap<>();
    error.put("status", status.value());
    error.put("message", message);
    error.put("timestamp", Instant.now().toString());
    return error;
  }
}
