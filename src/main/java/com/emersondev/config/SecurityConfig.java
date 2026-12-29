package com.emersondev.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.io.IOException;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@RequiredArgsConstructor
public class SecurityConfig {

  private final JwtAuthenticationFilter jwtAuthFilter;
  private final ObjectMapper objectMapper;

  @Value("${app.cors.allowed-origins:http://localhost:4200,https://tiendas-denraf.vercel.app}")
  private List<String> allowedOrigins;

  @Value("${app.swagger.public:false}")
  private boolean swaggerPublic;

  @Bean
  public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {

    http
            .cors(cors -> cors.configurationSource(corsConfigurationSource()))
            .csrf(AbstractHttpConfigurer::disable)
            .exceptionHandling(ex -> ex
                    .authenticationEntryPoint(authenticationEntryPoint())
                    .accessDeniedHandler(accessDeniedHandler()))
            .authorizeHttpRequests(auth -> {
              // Publico: solo login y registro (registro restringe rol en el controlador)
              auth.requestMatchers(HttpMethod.POST, "/api/auth/login", "/api/auth/register")
                      .permitAll();

              // Gestion de usuarios: exclusivamente ADMIN
              auth.requestMatchers("/api/auth/users", "/api/auth/users/**")
                      .hasRole("ADMIN");

              // Swagger / OpenAPI: solo publico cuando se habilita por entorno
              if (swaggerPublic) {
                auth.requestMatchers(
                        "/swagger-ui/**",
                        "/v3/api-docs/**",
                        "/swagger-ui.html").permitAll();
              } else {
                auth.requestMatchers(
                        "/swagger-ui/**",
                        "/v3/api-docs/**",
                        "/swagger-ui.html").hasRole("ADMIN");
              }

              // Configuracion global: lectura para POS, modificacion solo ADMIN
              auth.requestMatchers(HttpMethod.GET, "/api/settings", "/api/settings/**")
                      .hasAnyRole("ADMIN", "VENDOR");
              auth.requestMatchers("/api/settings", "/api/settings/**")
                      .hasRole("ADMIN");

              // Solo ADMIN puede crear/editar/reactivar/eliminar productos
              auth.requestMatchers(HttpMethod.POST, "/api/productos/**").hasRole("ADMIN");
              auth.requestMatchers(HttpMethod.PUT, "/api/productos/**").hasRole("ADMIN");
              auth.requestMatchers(HttpMethod.PATCH, "/api/productos/**").hasRole("ADMIN");
              auth.requestMatchers(HttpMethod.DELETE, "/api/productos/**").hasRole("ADMIN");

              // ADMIN y VENDOR pueden ver productos
              auth.requestMatchers(HttpMethod.GET, "/api/productos/**")
                      .hasAnyRole("ADMIN", "VENDOR");

              // Solo ADMIN ve dashboard y liquidacion
              auth.requestMatchers("/api/dashboard/**").hasRole("ADMIN");
              auth.requestMatchers("/api/liquidacion/**").hasRole("ADMIN");

              // ADMIN y VENDOR operan ventas y clientes; solo ADMIN puede eliminar clientes
              auth.requestMatchers("/api/ventas/**").hasAnyRole("ADMIN", "VENDOR");
              auth.requestMatchers(HttpMethod.DELETE, "/api/clientes/**").hasRole("ADMIN");
              auth.requestMatchers("/api/clientes/**").hasAnyRole("ADMIN", "VENDOR");

              // Movimientos: registro solo ADMIN, consulta ADMIN y VENDOR
              auth.requestMatchers(HttpMethod.POST, "/api/movimientos/**").hasRole("ADMIN");
              auth.requestMatchers(HttpMethod.GET, "/api/movimientos/**")
                      .hasAnyRole("ADMIN", "VENDOR");

              // Gastos y reportes: solo ADMIN
              auth.requestMatchers("/api/gastos/**").hasRole("ADMIN");
              auth.requestMatchers("/api/reportes/**").hasRole("ADMIN");

              // Gamification: rutas /admin/** primero para exigir ADMIN
              auth.requestMatchers("/api/gamification/admin/**").hasRole("ADMIN");
              auth.requestMatchers("/api/gamification/**").hasAnyRole("ADMIN", "VENDOR");

              // Notificaciones operativas y stream SSE en tiempo real
              auth.requestMatchers("/api/notificaciones/**").hasAnyRole("ADMIN", "VENDOR");

              // Cualquier otra ruta requiere autenticacion
              auth.anyRequest().authenticated();
            })
            .sessionManagement(session -> session
                    .sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class);

    return http.build();
  }

  @Bean
  public CorsConfigurationSource corsConfigurationSource() {
    CorsConfiguration configuration = new CorsConfiguration();
    configuration.setAllowedOrigins(allowedOrigins);
    configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS", "PATCH"));
    configuration.setAllowedHeaders(List.of("Authorization", "Content-Type", "Accept"));
    configuration.setExposedHeaders(List.of("Content-Disposition"));
    configuration.setMaxAge(3600L);

    UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
    source.registerCorsConfiguration("/**", configuration);
    return source;
  }

  @Bean
  public AuthenticationEntryPoint authenticationEntryPoint() {
    return (request, response, authException) ->
            writeJsonError(response, HttpStatus.UNAUTHORIZED, "No autenticado o token invalido");
  }

  @Bean
  public AccessDeniedHandler accessDeniedHandler() {
    return (request, response, accessDeniedException) ->
            writeJsonError(response, HttpStatus.FORBIDDEN,
                    "No tienes permisos para realizar esta accion");
  }

  private void writeJsonError(
          HttpServletResponse response,
          HttpStatus status,
          String message) throws IOException {
    response.setStatus(status.value());
    response.setContentType(MediaType.APPLICATION_JSON_VALUE);
    response.setCharacterEncoding("UTF-8");

    Map<String, Object> body = new LinkedHashMap<>();
    body.put("status", status.value());
    body.put("message", message);
    body.put("timestamp", Instant.now().toString());
    objectMapper.writeValue(response.getOutputStream(), body);
  }

  @Bean
  public AuthenticationManager authenticationManager(
          AuthenticationConfiguration config) throws Exception {
    return config.getAuthenticationManager();
  }

  @Bean
  public PasswordEncoder passwordEncoder() {
    return new BCryptPasswordEncoder();
  }
}
