package com.emersondev.application.usecase.producto;

import com.emersondev.domain.model.Producto;
import com.emersondev.domain.repository.ProductoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ObtenerProductosUseCase {

  private final ProductoRepository productoRepository;

  // Obtener todos
  public List<Producto> obtenerTodos() {
    return productoRepository.findAll();
  }

  // Obtener por ID
  public Optional<Producto> obtenerPorId(UUID id) {
    return productoRepository.findById(id);
  }

  // Obtener por categoría
  public List<Producto> obtenerPorCategoria(String category) {
    return productoRepository.findByCategory(category);
  }

  // Obtener solo activos
  public List<Producto> obtenerActivos() {
    return productoRepository.findByStatus("active");
  }

  // Obtener con stock bajo
  public List<Producto> obtenerConStockBajo() {
    return productoRepository.findByStockBajo();
  }
}
