package com.emersondev.infrastructure.web;

import com.emersondev.application.usecase.cliente.ActualizarClienteUseCase;
import com.emersondev.application.usecase.cliente.CrearClienteUseCase;
import com.emersondev.application.usecase.cliente.EliminarClienteUseCase;
import com.emersondev.application.usecase.cliente.ObtenerClientesUseCase;
import com.emersondev.application.usecase.configuracion.ActualizarConfiguracionUseCase;
import com.emersondev.application.usecase.configuracion.ObtenerConfiguracionUseCase;
import com.emersondev.application.usecase.gasto.EliminarGastoUseCase;
import com.emersondev.application.usecase.gasto.ObtenerGastosUseCase;
import com.emersondev.application.usecase.gasto.RegistrarGastoUseCase;
import com.emersondev.application.usecase.producto.ActualizarProductoUseCase;
import com.emersondev.application.usecase.producto.CrearProductoUseCase;
import com.emersondev.application.usecase.producto.EliminarProductoUseCase;
import com.emersondev.application.usecase.producto.ObtenerProductosUseCase;
import com.emersondev.config.JwtAuthenticationFilter;
import com.emersondev.config.SecurityConfig;
import com.emersondev.domain.model.CategoriaGasto;
import com.emersondev.domain.model.Gasto;
import com.emersondev.domain.model.RolUsuario;
import com.emersondev.domain.model.Usuario;
import com.emersondev.domain.repository.UsuarioRepository;
import com.emersondev.infrastructure.web.controller.ClienteController;
import com.emersondev.infrastructure.web.controller.ConfiguracionController;
import com.emersondev.infrastructure.web.controller.GastoController;
import com.emersondev.infrastructure.web.controller.GlobalExceptionHandler;
import com.emersondev.infrastructure.web.controller.ProductoController;
import com.emersondev.infrastructure.web.mapper.ClienteDtoMapper;
import com.emersondev.infrastructure.web.mapper.ProductoDtoMapper;
import com.emersondev.infrastructure.web.util.PaginationUtils;
import com.emersondev.security.JwtService;
import com.emersondev.security.UserDetailsServiceImpl;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = {
        ConfiguracionController.class,
        ClienteController.class,
        ProductoController.class,
        GastoController.class
})
@Import({
        SecurityConfig.class,
        JwtAuthenticationFilter.class,
        JwtService.class,
        UserDetailsServiceImpl.class,
        GlobalExceptionHandler.class,
        ClienteDtoMapper.class,
        ProductoDtoMapper.class
})
@ActiveProfiles("test")
@DisplayName("Fase 4 — Paginacion acotada, validacion DTO records y enums de dominio")
class PaginationAndValidationPhase4Test {

  @Autowired
  private MockMvc mockMvc;

  @MockitoBean
  private UsuarioRepository usuarioRepository;

  @MockitoBean
  private ObtenerConfiguracionUseCase obtenerConfiguracionUseCase;

  @MockitoBean
  private ActualizarConfiguracionUseCase actualizarConfiguracionUseCase;

  @MockitoBean
  private CrearClienteUseCase crearClienteUseCase;

  @MockitoBean
  private ObtenerClientesUseCase obtenerClientesUseCase;

  @MockitoBean
  private ActualizarClienteUseCase actualizarClienteUseCase;

  @MockitoBean
  private EliminarClienteUseCase eliminarClienteUseCase;

  @MockitoBean
  private CrearProductoUseCase crearProductoUseCase;

  @MockitoBean
  private ObtenerProductosUseCase obtenerProductosUseCase;

  @MockitoBean
  private ActualizarProductoUseCase actualizarProductoUseCase;

  @MockitoBean
  private EliminarProductoUseCase eliminarProductoUseCase;

  @MockitoBean
  private RegistrarGastoUseCase registrarGastoUseCase;

  @MockitoBean
  private ObtenerGastosUseCase obtenerGastosUseCase;

  @MockitoBean
  private EliminarGastoUseCase eliminarGastoUseCase;

  @Test
  @DisplayName("PaginationUtils acota page/size, aplica allowlist y resuelve aliases")
  void paginationUtils_enforcesBoundsAllowlistAndAliases() {
    Set<String> allowed = Set.of("createdAt", "categoria", "name");

    Pageable clamped = PaginationUtils.buildPageable(
            -5, 9999, "hackedField", "desc", allowed, Map.of("category", "categoria"), "createdAt");
    assertThat(clamped.getPageNumber()).isZero();
    assertThat(clamped.getPageSize()).isEqualTo(PaginationUtils.MAX_SIZE);
    assertThat(clamped.getSort().getOrderFor("createdAt")).isNotNull();
    assertThat(clamped.getSort().getOrderFor("createdAt").getDirection()).isEqualTo(Sort.Direction.DESC);

    Pageable aliased = PaginationUtils.buildPageable(
            2, 0, "category", "asc", allowed, Map.of("category", "categoria"), "createdAt");
    assertThat(aliased.getPageNumber()).isEqualTo(2);
    assertThat(aliased.getPageSize()).isEqualTo(PaginationUtils.DEFAULT_SIZE);
    assertThat(aliased.getSort().getOrderFor("categoria")).isNotNull();
    assertThat(aliased.getSort().getOrderFor("categoria").getDirection()).isEqualTo(Sort.Direction.ASC);
  }

  @Test
  @DisplayName("Gasto.getCategoryLabel nunca lanza NPE con categoria nula o desconocida y RolUsuario normaliza roles")
  void domainEnums_handleNullsAndNormalizeSafely() {
    Gasto gastoNulo = new Gasto();
    assertThat(gastoNulo.getCategoryLabel()).isEqualTo("Otros");

    gastoNulo.setCategory("  RENT ");
    assertThat(gastoNulo.getCategoryLabel()).isEqualTo("Alquiler");
    assertThat(CategoriaGasto.fromCode("desconocida")).isEqualTo(CategoriaGasto.OTHER);

    assertThat(RolUsuario.ADMIN.authority()).isEqualTo("ROLE_ADMIN");
    assertThat(RolUsuario.fromString("vendor")).contains(RolUsuario.VENDOR);
    assertThat(RolUsuario.fromString("VENDEDOR")).isEmpty();
  }

  @Test
  @WithMockUser(username = "admin@denraf.pe", roles = "ADMIN")
  @DisplayName("PUT /api/settings valida taxPercent, currency y tipos de cambio devolviendo 400")
  void settingsPut_validatesConfiguracionRequest() throws Exception {
    mockMvc.perform(put("/api/settings")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""
                            {
                              "currency": "BTC",
                              "taxPercent": 150.0,
                              "lowStockThreshold": -3,
                              "exchangeRateUSD": 0
                            }
                            """))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errores.currency").exists())
            .andExpect(jsonPath("$.errores.taxPercent").exists())
            .andExpect(jsonPath("$.errores.lowStockThreshold").exists())
            .andExpect(jsonPath("$.errores.exchangeRateUSD").exists());
  }

  @Test
  @WithMockUser(username = "admin@denraf.pe", roles = "ADMIN")
  @DisplayName("GET /api/productos y /api/clientes acotan size<=100, page>=0, mapean category->categoria y bloquean sortBy invalido")
  void paginatedEndpoints_clampBoundsAndWhitelistSort() throws Exception {
    when(obtenerProductosUseCase.obtenerTodos(isNull(), any(Pageable.class)))
            .thenReturn(Page.empty());
    when(obtenerClientesUseCase.obtenerTodos(isNull(), any(Pageable.class)))
            .thenReturn(Page.empty());

    mockMvc.perform(get("/api/productos")
                    .param("page", "-3")
                    .param("size", "5000")
                    .param("sortBy", "category")
                    .param("sortDir", "asc"))
            .andExpect(status().isOk());

    ArgumentCaptor<Pageable> prodPageable = ArgumentCaptor.forClass(Pageable.class);
    verify(obtenerProductosUseCase).obtenerTodos(isNull(), prodPageable.capture());
    assertThat(prodPageable.getValue().getPageNumber()).isZero();
    assertThat(prodPageable.getValue().getPageSize()).isEqualTo(100);
    assertThat(prodPageable.getValue().getSort().getOrderFor("categoria").getDirection())
            .isEqualTo(Sort.Direction.ASC);

    mockMvc.perform(get("/api/clientes")
                    .param("page", "-1")
                    .param("size", "250")
                    .param("sortBy", "campoInexistente"))
            .andExpect(status().isOk());

    ArgumentCaptor<Pageable> cliPageable = ArgumentCaptor.forClass(Pageable.class);
    verify(obtenerClientesUseCase).obtenerTodos(isNull(), cliPageable.capture());
    assertThat(cliPageable.getValue().getPageNumber()).isZero();
    assertThat(cliPageable.getValue().getPageSize()).isEqualTo(100);
    assertThat(cliPageable.getValue().getSort().getOrderFor("createdAt").getDirection())
            .isEqualTo(Sort.Direction.DESC);
  }

  @Test
  @WithMockUser(username = "admin@denraf.pe", roles = "ADMIN")
  @DisplayName("POST /api/clientes valida formato email y POST /api/gastos tolera category=null sin NPE")
  void clientesAndGastos_validateInputAndAvoidNpe() throws Exception {
    mockMvc.perform(post("/api/clientes")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""
                            {
                              "name": "Maria",
                              "email": "correo-invalido"
                            }
                            """))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errores.email").exists());

    UUID adminId = UUID.randomUUID();
    Usuario admin = new Usuario(adminId, "Admin", "admin@denraf.pe", "hash", "ADMIN", true, null);
    when(usuarioRepository.findByEmail("admin@denraf.pe")).thenReturn(Optional.of(admin));
    when(registrarGastoUseCase.ejecutar(any(Gasto.class))).thenAnswer(inv -> inv.getArgument(0));

    mockMvc.perform(post("/api/gastos")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""
                            {
                              "description": "Compra bolsas",
                              "amount": 25.50
                            }
                            """))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.categoryLabel").value("Otros"));

    mockMvc.perform(post("/api/gastos")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""
                            {
                              "description": "Gasto invalido",
                              "amount": 10.00,
                              "category": "hack"
                            }
                            """))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errores.category").exists());
  }
}
