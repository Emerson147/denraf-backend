package com.emersondev.infrastructure.web.controller;

import com.emersondev.application.usecase.configuracion.ActualizarConfiguracionUseCase;
import com.emersondev.application.usecase.configuracion.ObtenerConfiguracionUseCase;
import com.emersondev.domain.model.Configuracion;
import com.emersondev.infrastructure.web.dto.request.ConfiguracionRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/settings")
@RequiredArgsConstructor
public class ConfiguracionController {

  private final ObtenerConfiguracionUseCase obtenerConfiguracionUseCase;
  private final ActualizarConfiguracionUseCase actualizarConfiguracionUseCase;

  @GetMapping
  public ResponseEntity<Configuracion> obtenerConfiguracion() {
    return ResponseEntity.ok(obtenerConfiguracionUseCase.ejecutar());
  }

  @PutMapping
  public ResponseEntity<Configuracion> actualizarConfiguracion(
          @Valid @RequestBody ConfiguracionRequest request) {

    Configuracion cambios = Configuracion.builder()
            .businessName(request.businessName())
            .ruc(request.ruc())
            .address(request.address())
            .phone(request.phone())
            .currency(request.currency())
            .taxPercent(request.taxPercent())
            .ticketFooterMessage(request.ticketFooterMessage())
            .logoUrl(request.logoUrl())
            .ticketPrinter(request.ticketPrinter())
            .autoPrint(request.autoPrint())
            .emailNotifications(request.emailNotifications())
            .lowStockAlerts(request.lowStockAlerts())
            .lowStockThreshold(request.lowStockThreshold())
            .allowNegativeStock(request.allowNegativeStock())
            .exchangeRateUSD(request.exchangeRateUSD())
            .exchangeRateEUR(request.exchangeRateEUR())
            .yapeQrUrl(request.yapeQrUrl())
            .plinQrUrl(request.plinQrUrl())
            .yapePhone(request.yapePhone())
            .plinPhone(request.plinPhone())
            .moduleSizes(request.moduleSizes())
            .moduleColors(request.moduleColors())
            .moduleBrand(request.moduleBrand())
            .moduleExpiration(request.moduleExpiration())
            .moduleSerial(request.moduleSerial())
            .moduleWarranty(request.moduleWarranty())
            .build();

    return ResponseEntity.ok(actualizarConfiguracionUseCase.ejecutar(cambios));
  }
}
