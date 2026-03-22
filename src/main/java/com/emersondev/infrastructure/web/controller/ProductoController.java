package com.emersondev.infrastructure.web.controller;

import com.emersondev.application.usecase.producto.ActualizarProductoUseCase;
import com.emersondev.application.usecase.producto.CrearProductoUseCase;
import com.emersondev.application.usecase.producto.EliminarProductoUseCase;
import com.emersondev.application.usecase.producto.ObtenerProductosUseCase;
import com.emersondev.domain.exception.ProductoNotFoundException;
import com.emersondev.domain.model.Producto;
import com.emersondev.domain.model.Variante;
import com.emersondev.domain.repository.VarianteRepository;
import com.emersondev.infrastructure.web.dto.request.ProductoRequest;
import com.emersondev.infrastructure.web.dto.response.ProductoResponse;
import com.emersondev.infrastructure.web.dto.response.VarianteResponse;
import com.emersondev.infrastructure.web.mapper.ProductoDtoMapper;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/productos")
@RequiredArgsConstructor
public class ProductoController {

  private final CrearProductoUseCase crearProductoUseCase;
  private final ObtenerProductosUseCase obtenerProductosUseCase;
  private final ActualizarProductoUseCase actualizarProductoUseCase;
  private final EliminarProductoUseCase eliminarProductoUseCase;
  private final VarianteRepository varianteRepository;
  private final ProductoDtoMapper mapper;

  // POST /api/productos
  @PostMapping
  public ResponseEntity<ProductoResponse> crear(
          @Valid @RequestBody ProductoRequest request) {

    Producto producto = mapper.toDomain(request);
    List<Variante> variantes = mapper.toVariantesDomain(request.getVariantes());

    Producto creado = crearProductoUseCase.ejecutar(producto, variantes);

    // Cargar variantes para incluir en la respuesta
    List<VarianteResponse> variantesResponse = varianteRepository
            .findByProductId(creado.getId())
            .stream()
            .map(mapper::toVarianteResponse)
            .toList();

    ProductoResponse response = mapper.toResponse(creado);
    response.setVariantes(variantesResponse);

    return ResponseEntity.status(HttpStatus.CREATED).body(response);
  }

  // GET /api/productos
  @GetMapping
  public ResponseEntity<List<ProductoResponse>> obtenerTodos(
          @RequestParam(required = false) String category,
          @RequestParam(required = false) String status) {

    List<Producto> productos;

    if (category != null) {
      productos = obtenerProductosUseCase.obtenerPorCategoria(category);
    } else if (status != null) {
      productos = obtenerProductosUseCase.obtenerActivos();
    } else {
      productos = obtenerProductosUseCase.obtenerTodos();
    }

    List<ProductoResponse> responses = productos.stream()
            .map(producto -> {
              ProductoResponse response = mapper.toResponse(producto);
              List<VarianteResponse> variantes = varianteRepository
                      .findByProductId(producto.getId())
                      .stream()
                      .map(mapper::toVarianteResponse)
                      .toList();

              response.setVariantes(variantes);
              return response;
            })
            .toList();

    return ResponseEntity.ok(responses);
  }

  // GET /api/productos/{id}
  @GetMapping("/{id}")
  public ResponseEntity<ProductoResponse> obtenerPorId(@PathVariable UUID id) {

    Producto producto = obtenerProductosUseCase
            .obtenerPorId(id)
            .orElseThrow(() -> new ProductoNotFoundException(id.toString()));

    List<VarianteResponse> variantes = varianteRepository
            .findByProductId(id)
            .stream()
            .map(mapper::toVarianteResponse)
            .toList();

    ProductoResponse response = mapper.toResponse(producto);
    response.setVariantes(variantes);

    return ResponseEntity.ok(response);
  }

  // GET /api/productos/{id}/variantes
  @GetMapping("/{id}/variantes")
  public ResponseEntity<List<VarianteResponse>> obtenerVariantes(
          @PathVariable UUID id) {
    List<VarianteResponse> variantes = varianteRepository
            .findByProductId(id)
            .stream()
            .map(mapper::toVarianteResponse)
            .toList();
    return ResponseEntity.ok(variantes);
  }

  // GET /api/productos/stock-bajo
  @GetMapping("/stock-bajo")
  public ResponseEntity<List<ProductoResponse>> obtenerStockBajo() {

    List<ProductoResponse> responses =
            obtenerProductosUseCase.obtenerConStockBajo()
                    .stream()
                    .map(producto -> {
                      ProductoResponse response = mapper.toResponse(producto);
                      List<VarianteResponse> variantes = varianteRepository
                                      .findByProductId(producto.getId())
                                      .stream()
                                      .map(mapper::toVarianteResponse)
                                      .toList();
                      response.setVariantes(variantes);
                      return response;
                    })
                    .toList();

    return ResponseEntity.ok(responses);
  }

  // PUT /api/productos/{id}
  @PutMapping("/{id}")
  public ResponseEntity<ProductoResponse> actualizar(
          @PathVariable UUID id,
          @Valid @RequestBody ProductoRequest request) {

    Producto productoActualizado = mapper.toDomain(request);
    Producto actualizado = actualizarProductoUseCase
            .ejecutar(id, productoActualizado);
    return ResponseEntity.ok(mapper.toResponse(actualizado));
  }

  // DELETE /api/productos/{id}
  @DeleteMapping("/{id}")
  public ResponseEntity<Void> eliminar(@PathVariable UUID id) {
    eliminarProductoUseCase.ejecutar(id);
    return ResponseEntity.noContent().build();
  }
}
