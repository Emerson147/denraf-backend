package com.emersondev.infrastructure.persistence.mapper;

import com.emersondev.domain.model.Venta;
import com.emersondev.domain.model.VentaItem;
import com.emersondev.infrastructure.persistence.entity.VentaEntity;
import com.emersondev.infrastructure.persistence.entity.VentaItemEntity;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

@Component
public class VentaMapper {

  public VentaEntity toEntity(Venta venta) {
    if (venta == null) return null;

    VentaEntity entity = new VentaEntity();
    entity.setId(venta.getId());
    entity.setSaleNumber(venta.getSaleNumber());
    entity.setUserId(venta.getUserId());
    entity.setVendedorId(venta.getVendedorId());
    entity.setCustomerId(venta.getCustomerId());
    entity.setSubtotal(venta.getSubtotal());
    entity.setDiscount(venta.getDiscount());
    entity.setTax(venta.getTax());
    entity.setTotal(venta.getTotal());
    entity.setPaymentMethod(venta.getPaymentMethod());
    entity.setStatus(venta.getStatus());
    entity.setNotes(venta.getNotes());
    entity.setCreatedBy(venta.getCreatedBy());
    entity.setVersion(venta.getVersion());
    entity.setCreatedAt(venta.getCreatedAt());

    List<VentaItemEntity> itemEntities = new ArrayList<>();
    if (venta.getItems() != null) {
      venta.getItems().stream()
              .filter(Objects::nonNull)
              .map(item -> toItemEntity(item, entity))
              .forEach(itemEntities::add);
    }
    entity.setItems(itemEntities);

    return entity;
  }

  public Venta toDomain(VentaEntity entity) {
    if (entity == null) return null;

    Venta venta = new Venta();
    venta.setId(entity.getId());
    venta.setSaleNumber(entity.getSaleNumber());
    venta.setUserId(entity.getUserId());
    venta.setVendedorId(entity.getVendedorId());
    venta.setCustomerId(entity.getCustomerId());
    venta.setSubtotal(entity.getSubtotal());
    venta.setDiscount(entity.getDiscount());
    venta.setTax(entity.getTax());
    venta.setTotal(entity.getTotal());
    venta.setPaymentMethod(entity.getPaymentMethod());
    venta.setStatus(entity.getStatus());
    venta.setNotes(entity.getNotes());
    venta.setCreatedBy(entity.getCreatedBy());
    venta.setVersion(entity.getVersion());
    venta.setCreatedAt(entity.getCreatedAt());

    List<VentaItem> items = new ArrayList<>();
    if (entity.getItems() != null) {
      entity.getItems().stream()
              .filter(Objects::nonNull)
              .map(this::toItemDomain)
              .forEach(items::add);
    }
    venta.setItems(items);

    return venta;
  }

  private VentaItemEntity toItemEntity(VentaItem item, VentaEntity ventaEntity) {
    VentaItemEntity entity = new VentaItemEntity();
    entity.setId(item.getId());
    entity.setVenta(ventaEntity);
    entity.setProductId(item.getProductId());
    entity.setVarianteId(item.getVarianteId());
    entity.setProductName(item.getProductName());
    entity.setQuantity(item.getQuantity());
    entity.setSize(item.getSize());
    entity.setColor(item.getColor());
    entity.setUnitPrice(item.getUnitPrice());
    entity.setUnitCost(item.getUnitCost());
    entity.setSubtotal(item.getSubtotal());
    return entity;
  }

  private VentaItem toItemDomain(VentaItemEntity entity) {
    VentaItem item = new VentaItem();
    item.setId(entity.getId());
    item.setSaleId(entity.getVenta() != null ? entity.getVenta().getId() : null);
    item.setProductId(entity.getProductId());
    item.setVarianteId(entity.getVarianteId());
    item.setProductName(entity.getProductName());
    item.setQuantity(entity.getQuantity());
    item.setSize(entity.getSize());
    item.setColor(entity.getColor());
    item.setUnitPrice(entity.getUnitPrice());
    item.setUnitCost(entity.getUnitCost());
    item.setSubtotal(entity.getSubtotal());
    return item;
  }
}
