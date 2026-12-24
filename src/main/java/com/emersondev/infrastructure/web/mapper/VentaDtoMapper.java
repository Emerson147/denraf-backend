package com.emersondev.infrastructure.web.mapper;

import com.emersondev.domain.model.Venta;
import com.emersondev.domain.model.VentaItem;
import com.emersondev.infrastructure.web.dto.request.VentaItemRequest;
import com.emersondev.infrastructure.web.dto.request.VentaRequest;
import com.emersondev.infrastructure.web.dto.response.VentaItemResponse;
import com.emersondev.infrastructure.web.dto.response.VentaResponse;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class VentaDtoMapper {

  public Venta toDomain(VentaRequest request) {
    if (request == null) {
      return null;
    }

    Venta venta = new Venta();
    venta.setCustomerId(request.customerId());
    venta.setDiscount(request.discount());
    venta.setTax(request.tax());
    venta.setPaymentMethod(request.paymentMethod());
    venta.setNotes(request.notes());

    if (request.items() != null) {
      venta.setItems(request.items().stream()
              .map(this::toItemDomain)
              .toList());
    }

    return venta;
  }

  public VentaResponse toResponse(Venta venta) {
    if (venta == null) {
      return null;
    }

    List<VentaItemResponse> items = venta.getItems() != null
            ? venta.getItems().stream().map(this::toItemResponse).toList()
            : null;

    int totalItems = venta.getItems() != null
            ? venta.getItems().stream()
            .mapToInt(item -> item.getQuantity() != null ? item.getQuantity() : 0)
            .sum()
            : 0;

    return new VentaResponse(
            venta.getId(),
            venta.getSaleNumber(),
            venta.getUserId(),
            venta.getVendedorId(),
            venta.getCustomerId(),
            items,
            venta.getSubtotal(),
            venta.getDiscount(),
            venta.getTax(),
            venta.getTotal(),
            venta.getPaymentMethod(),
            venta.getStatus(),
            venta.getNotes(),
            venta.getCreatedBy(),
            venta.getCreatedAt(),
            totalItems
    );
  }

  private VentaItem toItemDomain(VentaItemRequest request) {
    VentaItem item = new VentaItem();
    item.setProductId(request.productId());
    item.setVarianteId(request.varianteId());
    item.setQuantity(request.quantity());
    item.setSize(request.size());
    item.setColor(request.color());
    return item;
  }

  private VentaItemResponse toItemResponse(VentaItem item) {
    return new VentaItemResponse(
            item.getId(),
            item.getProductId(),
            item.getVarianteId(),
            item.getProductName(),
            item.getQuantity(),
            item.getSize(),
            item.getColor(),
            item.getUnitPrice(),
            item.getSubtotal()
    );
  }
}
