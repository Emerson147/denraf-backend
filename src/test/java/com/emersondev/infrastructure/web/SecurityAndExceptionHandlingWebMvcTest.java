package com.emersondev.infrastructure.web;

import com.emersondev.application.usecase.configuracion.ActualizarConfiguracionUseCase;
import com.emersondev.application.usecase.configuracion.ObtenerConfiguracionUseCase;
import com.emersondev.application.usecase.gamification.GestionarGamificacionUseCase;
import com.emersondev.application.usecase.gasto.EliminarGastoUseCase;
import com.emersondev.application.usecase.gasto.ObtenerGastosUseCase;
import com.emersondev.application.usecase.gasto.RegistrarGastoUseCase;
import com.emersondev.application.usecase.notificacion.GestionarNotificacionesUseCase;
import com.emersondev.application.usecase.reportes.ExportarReporteUseCase;
import com.emersondev.application.usecase.reportes.ObtenerReporteUseCase;
import com.emersondev.application.usecase.venta.CancelarVentaUseCase;
import com.emersondev.application.usecase.venta.ObtenerVentasUseCase;
import com.emersondev.application.usecase.venta.RegistrarVentaUseCase;
import com.emersondev.config.JwtAuthenticationFilter;
import com.emersondev.config.SecurityConfig;
import com.emersondev.domain.model.Configuracion;
import com.emersondev.domain.model.Gasto;
import com.emersondev.domain.model.Goal;
import com.emersondev.domain.model.Notificacion;
import com.emersondev.domain.model.ReporteVentas;
import com.emersondev.domain.model.Usuario;
import com.emersondev.domain.model.Venta;
import com.emersondev.domain.repository.UsuarioRepository;
import com.emersondev.infrastructure.realtime.SseNotificacionBroadcaster;
import com.emersondev.infrastructure.web.controller.AuthController;
import com.emersondev.infrastructure.web.controller.ConfiguracionController;
import com.emersondev.infrastructure.web.controller.GamificationController;
import com.emersondev.infrastructure.web.controller.GastoController;
import com.emersondev.infrastructure.web.controller.GlobalExceptionHandler;
import com.emersondev.infrastructure.web.controller.NotificacionController;
import com.emersondev.infrastructure.web.controller.ReporteController;
import com.emersondev.infrastructure.web.controller.VentaController;
import com.emersondev.infrastructure.web.mapper.VentaDtoMapper;
import com.emersondev.security.JwtService;
import com.emersondev.security.UserDetailsServiceImpl;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = {
        AuthController.class,
        ConfiguracionController.class,
        GamificationController.class,
        GastoController.class,
        NotificacionController.class,
        ReporteController.class,
        VentaController.class
})
@Import({
        SecurityConfig.class,
        JwtAuthenticationFilter.class,
        JwtService.class,
        UserDetailsServiceImpl.class,
        GlobalExceptionHandler.class,
        VentaDtoMapper.class
})
@ActiveProfiles("test")
@DisplayName("Seguridad RBAC, filtro JWT y manejo global de errores")
class SecurityAndExceptionHandlingWebMvcTest {

  @Autowired
  private MockMvc mockMvc;

  @Autowired
  private JwtService jwtService;

  @Autowired
  private PasswordEncoder passwordEncoder;

  @MockitoBean
  private UsuarioRepository usuarioRepository;

  @MockitoBean
  private ObtenerConfiguracionUseCase obtenerConfiguracionUseCase;

  @MockitoBean
  private ActualizarConfiguracionUseCase actualizarConfiguracionUseCase;

  @MockitoBean
  private GestionarGamificacionUseCase gestionarGamificacionUseCase;

  @MockitoBean
  private ObtenerReporteUseCase obtenerReporteUseCase;

  @MockitoBean
  private ExportarReporteUseCase exportarReporteUseCase;

  @MockitoBean
  private RegistrarVentaUseCase registrarVentaUseCase;

  @MockitoBean
  private ObtenerVentasUseCase obtenerVentasUseCase;

  @MockitoBean
  private CancelarVentaUseCase cancelarVentaUseCase;

  @MockitoBean
  private RegistrarGastoUseCase registrarGastoUseCase;

  @MockitoBean
  private ObtenerGastosUseCase obtenerGastosUseCase;

  @MockitoBean
  private EliminarGastoUseCase eliminarGastoUseCase;

  @MockitoBean
  private GestionarNotificacionesUseCase gestionarNotificacionesUseCase;

  @MockitoBean
  private SseNotificacionBroadcaster sseNotificacionBroadcaster;

  @Test
  @DisplayName("GET/PUT/DELETE /api/auth/users sin token responden 401 JSON")
  void authUsersEndpoints_requireAuthentication() throws Exception {
    UUID id = UUID.randomUUID();

    mockMvc.perform(get("/api/auth/users"))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.status").value(401));

    mockMvc.perform(put("/api/auth/users/{id}", id)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"rol\":\"ADMIN\"}"))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.status").value(401));

    mockMvc.perform(delete("/api/auth/users/{id}", id))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.status").value(401));
  }

  @Test
  @WithMockUser(username = "vendor@denraf.pe", roles = "VENDOR")
  @DisplayName("VENDOR recibe 403 en endpoints administrativos de usuarios, settings y gamification")
  void vendorRole_isForbiddenOnAdminEndpoints() throws Exception {
    UUID id = UUID.randomUUID();

    mockMvc.perform(get("/api/auth/users"))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.status").value(403));

    mockMvc.perform(put("/api/auth/users/{id}", id)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"nombre\":\"Hacker\"}"))
            .andExpect(status().isForbidden());

    mockMvc.perform(put("/api/settings")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"businessName\":\"Hijacked\"}"))
            .andExpect(status().isForbidden());

    mockMvc.perform(post("/api/gamification/admin/goals")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"userId\":\"" + id + "\",\"target\":10}"))
            .andExpect(status().isForbidden());

    mockMvc.perform(delete("/api/gamification/admin/goals/{id}", id))
            .andExpect(status().isForbidden());
  }

  @Test
  @WithMockUser(username = "vendor@denraf.pe", roles = "VENDOR")
  @DisplayName("VENDOR puede leer GET /api/settings para operar POS")
  void vendorRole_canReadSettings() throws Exception {
    Configuracion config = Configuracion.builder().businessName("DenRaf").build();
    when(obtenerConfiguracionUseCase.ejecutar()).thenReturn(config);

    mockMvc.perform(get("/api/settings"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.businessName").value("DenRaf"));
  }

  @Test
  @DisplayName("Registro anonimo nunca permite escalar a ADMIN y asigna VENDOR (no VENDEDOR)")
  void anonymousRegister_forcesVendorRoleAndUsesConfiguredExpiration() throws Exception {
    when(usuarioRepository.existsByEmail("nuevo@denraf.pe")).thenReturn(false);
    when(usuarioRepository.save(any(Usuario.class))).thenAnswer(inv -> {
      Usuario u = inv.getArgument(0);
      u.setId(UUID.randomUUID());
      return u;
    });

    mockMvc.perform(post("/api/auth/register")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""
                            {
                              "nombre": "Nuevo Usuario",
                              "email": "NUEVO@denraf.pe",
                              "password": "Password123!",
                              "rol": "ADMIN"
                            }
                            """))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.email").value("nuevo@denraf.pe"))
            .andExpect(jsonPath("$.rol").value("VENDOR"))
            .andExpect(jsonPath("$.expiresIn").value(3600000));
  }

  @Test
  @WithMockUser(username = "admin@denraf.pe", roles = "ADMIN")
  @DisplayName("ADMIN autenticado si puede registrar otro ADMIN")
  void adminRegister_canAssignAdminRole() throws Exception {
    when(usuarioRepository.existsByEmail("admin2@denraf.pe")).thenReturn(false);
    when(usuarioRepository.save(any(Usuario.class))).thenAnswer(inv -> {
      Usuario u = inv.getArgument(0);
      u.setId(UUID.randomUUID());
      return u;
    });

    mockMvc.perform(post("/api/auth/register")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""
                            {
                              "nombre": "Admin Dos",
                              "email": "admin2@denraf.pe",
                              "password": "Password123!",
                              "rol": "ADMIN"
                            }
                            """))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.rol").value("ADMIN"));
  }

  @Test
  @DisplayName("Login con credenciales invalidas devuelve 401 (nunca 500)")
  void login_withBadCredentials_returns401() throws Exception {
    Usuario usuario = new Usuario(
            UUID.randomUUID(), "Admin", "admin@denraf.pe",
            passwordEncoder.encode("ClaveReal123!"), "ADMIN", true, null);
    when(usuarioRepository.findByEmail("admin@denraf.pe")).thenReturn(Optional.of(usuario));

    mockMvc.perform(post("/api/auth/login")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""
                            {
                              "email": "admin@denraf.pe",
                              "password": "ClaveIncorrecta"
                            }
                            """))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.status").value(401));
  }

  @Test
  @DisplayName("Login de usuario inhabilitado (activo=false) devuelve 401")
  void login_withDisabledUser_returns401() throws Exception {
    Usuario inactivo = new Usuario(
            UUID.randomUUID(), "ExVendedor", "ex@denraf.pe",
            passwordEncoder.encode("Password123!"), "VENDOR", false, null);
    when(usuarioRepository.findByEmail("ex@denraf.pe")).thenReturn(Optional.of(inactivo));

    mockMvc.perform(post("/api/auth/login")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""
                            {
                              "email": "ex@denraf.pe",
                              "password": "Password123!"
                            }
                            """))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.status").value(401));
  }

  @Test
  @DisplayName("Token JWT corrupto no causa 500 en rutas protegidas ni bloquea login")
  void malformedJwt_doesNotCause500() throws Exception {
    mockMvc.perform(get("/api/settings")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer token.invalido.corrupto"))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.status").value(401));

    Usuario usuario = new Usuario(
            UUID.randomUUID(), "Admin", "admin@denraf.pe",
            passwordEncoder.encode("Password123!"), "ADMIN", true, null);
    when(usuarioRepository.findByEmail("admin@denraf.pe")).thenReturn(Optional.of(usuario));

    mockMvc.perform(post("/api/auth/login")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer token.expirado.viejo")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""
                            {
                              "email": "admin@denraf.pe",
                              "password": "Password123!"
                            }
                            """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.token").isNotEmpty());
  }

  @Test
  @DisplayName("JWT valido de usuario deshabilitado es rechazado con 401 por el filtro")
  void validJwt_ofDisabledUser_isRejectedWith401() throws Exception {
    Usuario inactivo = new Usuario(
            UUID.randomUUID(), "ExAdmin", "exadmin@denraf.pe",
            "hash", "ADMIN", false, null);
    when(usuarioRepository.findByEmail("exadmin@denraf.pe")).thenReturn(Optional.of(inactivo));

    String token = jwtService.generateToken(
            User.withUsername("exadmin@denraf.pe").password("hash").authorities("ROLE_ADMIN").build(),
            "ADMIN");

    mockMvc.perform(get("/api/auth/users")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
            .andExpect(status().isUnauthorized());
  }

  @Test
  @WithMockUser(username = "admin@denraf.pe", roles = "ADMIN")
  @DisplayName("ADMIN no puede inhabilitar su propia cuenta (409) y errores de concurrencia devuelven 409")
  void adminSelfDelete_andOptimisticLock_return409() throws Exception {
    UUID adminId = UUID.randomUUID();
    Usuario admin = new Usuario(adminId, "Admin", "admin@denraf.pe", "hash", "ADMIN", true, null);
    when(usuarioRepository.findById(adminId)).thenReturn(Optional.of(admin));

    mockMvc.perform(delete("/api/auth/users/{id}", adminId))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.status").value(409));

    mockMvc.perform(put("/api/auth/users/{id}", adminId)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"rol\":\"VENDOR\"}"))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.status").value(409));

    UUID inactiveId = UUID.randomUUID();
    Usuario inactivo = new Usuario(inactiveId, "Vendedor", "vend@denraf.pe", "hash", "VENDOR", false, null);
    when(usuarioRepository.findById(inactiveId)).thenReturn(Optional.of(inactivo));

    mockMvc.perform(patch("/api/auth/users/{id}/reactivate", inactiveId))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.message").value("Usuario reactivado con exito"));

    when(actualizarConfiguracionUseCase.ejecutar(any()))
            .thenThrow(new OptimisticLockingFailureException("version mismatch"));

    mockMvc.perform(put("/api/settings")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"businessName\":\"DenRaf\"}"))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.status").value(409));
  }

  @Test
  @WithMockUser(username = "admin@denraf.pe", roles = "ADMIN")
  @DisplayName("POST /api/gamification/admin/goals valida DTO y responde 201 para ADMIN")
  void adminGoals_validatesAndCreatesForAdmin() throws Exception {
    UUID targetUserId = UUID.randomUUID();
    Goal creada = new Goal();
    creada.setUserId(targetUserId);
    creada.setMetric("sales_count");
    creada.setTarget(15);
    creada.setStatus("active");
    when(gestionarGamificacionUseCase.asignarMetaComoAdmin(
            eq(targetUserId), any(), any(), eq("sales_count"), eq(15)))
            .thenReturn(creada);

    mockMvc.perform(post("/api/gamification/admin/goals")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"userId\":\"" + targetUserId + "\",\"metric\":\"sales_count\",\"target\":15}"))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.target").value(15));

    mockMvc.perform(post("/api/gamification/admin/goals")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"target\":-5}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errores.userId").exists())
            .andExpect(jsonPath("$.errores.target").exists());
  }

  @Test
  @WithMockUser(username = "admin@denraf.pe", roles = "ADMIN")
  @DisplayName("Exportar reporte sanitiza Content-Disposition contra inyeccion de headers")
  void exportReport_sanitizesContentDispositionHeader() throws Exception {
    ReporteVentas reporte = new ReporteVentas();
    when(obtenerReporteUseCase.ejecutar(any(), any(), eq("semana"))).thenReturn(reporte);
    when(exportarReporteUseCase.exportarCSV(reporte))
            .thenReturn("a,b\n".getBytes(StandardCharsets.UTF_8));

    mockMvc.perform(get("/api/reportes/exportar/csv")
                    .param("periodo", "../../evil; filename=pwn.exe"))
            .andExpect(status().isOk())
            .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION,
                    containsString("reporte-denraf-semana.csv")))
            .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION,
                    not(containsString("evil"))));
  }

  @Test
  @WithMockUser(username = "vendor1@denraf.pe", roles = "VENDOR")
  @DisplayName("POST /api/ventas ignora userId/vendedorId/createdBy suplantados y bloquea cancelar ventas ajenas")
  void ventas_preventsIdentitySpoofingAndCrossVendorCancellation() throws Exception {
    UUID realVendorId = UUID.randomUUID();
    UUID otherVendorId = UUID.randomUUID();
    UUID productId = UUID.randomUUID();
    UUID foreignSaleId = UUID.randomUUID();

    Usuario realVendor = new Usuario(
            realVendorId, "Carlos", "vendor1@denraf.pe", "hash", "VENDOR", true, null);
    when(usuarioRepository.findByEmail("vendor1@denraf.pe")).thenReturn(Optional.of(realVendor));
    when(registrarVentaUseCase.ejecutar(any(Venta.class))).thenAnswer(inv -> inv.getArgument(0));

    mockMvc.perform(post("/api/ventas")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""
                            {
                              "userId": "%s",
                              "vendedorId": "%s",
                              "createdBy": "Suplantado",
                              "paymentMethod": "yape",
                              "items": [{"productId": "%s", "quantity": 1}]
                            }
                            """.formatted(otherVendorId, otherVendorId, productId)))
            .andExpect(status().isCreated());

    ArgumentCaptor<Venta> ventaCaptor = ArgumentCaptor.forClass(Venta.class);
    verify(registrarVentaUseCase).ejecutar(ventaCaptor.capture());
    assertThat(ventaCaptor.getValue().getVendedorId()).isEqualTo(realVendorId);
    assertThat(ventaCaptor.getValue().getUserId()).isEqualTo(realVendorId);
    assertThat(ventaCaptor.getValue().getCreatedBy()).isEqualTo("Carlos");

    Venta foreignSale = new Venta();
    foreignSale.setId(foreignSaleId);
    foreignSale.setVendedorId(otherVendorId);
    when(obtenerVentasUseCase.obtenerPorId(foreignSaleId)).thenReturn(foreignSale);

    mockMvc.perform(post("/api/ventas/{id}/cancelar", foreignSaleId))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.status").value(403));

    verify(cancelarVentaUseCase, never()).ejecutar(any());
  }

  @Test
  @WithMockUser(username = "admin@denraf.pe", roles = "ADMIN")
  @DisplayName("POST /api/gastos fuerza userId desde el usuario autenticado ignorando el body")
  void gastos_forcesAuthenticatedUserId() throws Exception {
    UUID realAdminId = UUID.randomUUID();
    UUID spoofedId = UUID.randomUUID();
    Usuario admin = new Usuario(
            realAdminId, "Admin", "admin@denraf.pe", "hash", "ADMIN", true, null);

    when(usuarioRepository.findByEmail("admin@denraf.pe")).thenReturn(Optional.of(admin));
    when(registrarGastoUseCase.ejecutar(any(Gasto.class))).thenAnswer(inv -> inv.getArgument(0));

    mockMvc.perform(post("/api/gastos")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""
                            {
                              "description": "Alquiler local",
                              "amount": 500.00,
                              "category": "rent",
                              "userId": "%s"
                            }
                            """.formatted(spoofedId)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.userId").value(realAdminId.toString()));
  }

  @Test
  @WithMockUser(username = "admin@denraf.pe", roles = "ADMIN")
  @DisplayName("PUT /api/settings valida URLs http(s) y permite guardar configuracion valida")
  void settings_validatesUrlsAndAllowsAdminUpdate() throws Exception {
    mockMvc.perform(put("/api/settings")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""
                            {
                              "businessName": "DenRaf Atelier",
                              "taxPercent": 0.0,
                              "logoUrl": "javascript:alert(1)"
                            }
                            """))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errores.logoUrl").exists());

    Configuracion saved = Configuracion.builder()
            .id(UUID.randomUUID())
            .businessName("DenRaf Atelier")
            .currency("PEN")
            .taxPercent(0.0)
            .logoUrl("https://cdn.denraf.pe/logo.png")
            .yapeQrUrl("https://cdn.denraf.pe/yape.png")
            .lowStockAlerts(true)
            .lowStockThreshold(3)
            .build();
    when(actualizarConfiguracionUseCase.ejecutar(any(Configuracion.class))).thenReturn(saved);

    mockMvc.perform(put("/api/settings")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""
                            {
                              "businessName": "DenRaf Atelier",
                              "currency": "PEN",
                              "taxPercent": 0.0,
                              "logoUrl": "https://cdn.denraf.pe/logo.png",
                              "yapeQrUrl": "https://cdn.denraf.pe/yape.png",
                              "lowStockAlerts": true,
                              "lowStockThreshold": 3
                            }
                            """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.businessName").value("DenRaf Atelier"))
            .andExpect(jsonPath("$.taxPercent").value(0.0));
  }

  @Test
  @WithMockUser(username = "vendor@denraf.pe", roles = "VENDOR")
  @DisplayName("GET /api/notificaciones retorna alertas visibles para usuario autenticado")
  void notificaciones_listsForAuthenticatedUser() throws Exception {
    UUID userId = UUID.randomUUID();
    Usuario vendor = new Usuario();
    vendor.setId(userId);
    vendor.setEmail("vendor@denraf.pe");
    vendor.setRol("VENDOR");

    Notificacion alerta = Notificacion.builder()
            .id(UUID.randomUUID())
            .type("warning")
            .priority("important")
            .category("stock")
            .title("Stock bajo")
            .message("Polo bajó a 2 u.")
            .icon("warning")
            .actionRoute("/inventario/productos")
            .read(false)
            .build();

    when(usuarioRepository.findByEmail("vendor@denraf.pe")).thenReturn(Optional.of(vendor));
    when(gestionarNotificacionesUseCase.listar(eq(userId), eq(false), eq(60)))
            .thenReturn(java.util.List.of(alerta));

    mockMvc.perform(get("/api/notificaciones"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].title").value("Stock bajo"))
            .andExpect(jsonPath("$[0].category").value("stock"));
  }
}
