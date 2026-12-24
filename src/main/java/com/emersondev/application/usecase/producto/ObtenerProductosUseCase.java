package com.emersondev.application.usecase.producto;

import com.emersondev.domain.exception.ProductoNotFoundException;
import com.emersondev.domain.model.Producto;
import com.emersondev.domain.model.Variante;
import com.emersondev.domain.repository.ProductoRepository;
import com.emersondev.domain.repository.VarianteRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ObtenerProductosUseCase {

  private final ProductoRepository productoRepository;
  private final VarianteRepository varianteRepository;

  public Page<Producto> obtenerTodos(String categoria, Pageable pageable) {
    Page<Producto> page = (categoria != null && !categoria.isBlank())
            ? productoRepository.findByCategoriaPaginado(categoria.trim(), pageable)
            : productoRepository.findAllPaginado(pageable);

    cargarVariantes(page.getContent());
    return page;
  }

  public Producto obtenerPorId(UUID id) {
    Producto producto = productoRepository.findById(id)
            .orElseThrow(() -> new ProductoNotFoundException(id.toString()));

    producto.setVariantes(varianteRepository.findByProductId(id));
    return producto;
  }

  public List<Producto> obtenerPorCategoria(String category) {
    List<Producto> productos = productoRepository.findByCategory(category);
    cargarVariantes(productos);
    return productos;
  }

  public List<Producto> obtenerActivos() {
    List<Producto> productos = productoRepository.findByStatus("active");
    cargarVariantes(productos);
    return productos;
  }

  public List<Producto> obtenerConStockBajo() {
    List<Producto> productos = productoRepository.findByStockBajo();
    cargarVariantes(productos);
    return productos;
  }

  public List<Variante> obtenerVariantes(UUID productoId) {
    return varianteRepository.findByProductId(productoId);
  }

  private void cargarVariantes(List<Producto> productos) {
    productos.forEach(p ->
            p.setVariantes(varianteRepository.findByProductId(p.getId())));
  }
}
