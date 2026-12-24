package com.emersondev.infrastructure.web.mapper;

import com.emersondev.domain.model.Producto;
import com.emersondev.domain.model.Variante;
import com.emersondev.infrastructure.web.dto.request.ProductoRequest;
import com.emersondev.infrastructure.web.dto.request.VarianteRequest;
import com.emersondev.infrastructure.web.dto.response.ProductoResponse;
import com.emersondev.infrastructure.web.dto.response.VarianteResponse;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class ProductoDtoMapper {

  public Producto toDomain(ProductoRequest request) {
    Producto producto = new Producto();
    producto.setName(request.name());
    producto.setCategoria(request.category());
    producto.setBrand(request.brand());
    producto.setPrice(request.price());
    producto.setCost(request.cost());
    producto.setStock(request.stock());
    producto.setMinStock(request.minStock());
    producto.setSizes(request.sizes());
    producto.setColors(request.colors());
    producto.setImage(request.image());
    producto.setBarcode(request.barcode());
    producto.setStatus(request.status());
    return producto;
  }

  public List<Variante> toVariantesDomain(List<VarianteRequest> requests) {
    if (requests == null) {
      return null;
    }
    return requests.stream()
            .map(this::toVarianteDomain)
            .toList();
  }

  public ProductoResponse toResponse(Producto producto) {
    List<VarianteResponse> variants = producto.getVariantes() != null
            ? producto.getVariantes().stream().map(this::toVarianteResponse).toList()
            : null;

    return new ProductoResponse(
            producto.getId(),
            producto.getName(),
            producto.getCategoria(),
            producto.getBrand(),
            producto.getPrice(),
            producto.getCost(),
            producto.getStock(),
            producto.getMinStock(),
            producto.getSizes(),
            producto.getColors(),
            producto.getImage(),
            producto.getBarcode(),
            producto.getStatus(),
            producto.getCreatedAt(),
            producto.getUpdatedAt(),
            producto.tieneStockBajo(),
            producto.calcularGanancia(),
            variants
    );
  }

  public VarianteResponse toVarianteResponse(Variante variante) {
    return new VarianteResponse(
            variante.getId(),
            variante.getProductId(),
            variante.getSize(),
            variante.getColor(),
            variante.getStock(),
            variante.getBarcode(),
            variante.tieneStock()
    );
  }

  private Variante toVarianteDomain(VarianteRequest request) {
    Variante variante = new Variante();
    variante.setId(request.id());
    variante.setSize(request.size());
    variante.setColor(request.color());
    variante.setStock(request.stock() != null ? request.stock() : 0);
    variante.setBarcode(request.barcode());
    return variante;
  }
}
