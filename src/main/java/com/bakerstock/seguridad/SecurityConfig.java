package com.bakerstock.seguridad;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

	private final AccesoDenegadoHandler accesoDenegadoHandler;

	public SecurityConfig(AccesoDenegadoHandler accesoDenegadoHandler) {
		this.accesoDenegadoHandler = accesoDenegadoHandler;
	}

	@Bean
	public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
		http
				.authorizeHttpRequests(auth -> auth
						.requestMatchers("/").permitAll()
						.requestMatchers("/css/**").permitAll()
						.requestMatchers("/js/**").permitAll()
						.requestMatchers("/salud").permitAll()
						.requestMatchers("/login", "/recuperar", "/restablecer").permitAll()
						.requestMatchers("/admin/usuarios/**").hasRole("ADMINISTRADOR")
						.requestMatchers("/auditoria").hasRole("ADMINISTRADOR")
						.requestMatchers("/proveedores").hasAnyRole("COMPRADOR", "ADMINISTRADOR")
						.requestMatchers("/proveedores/nuevo").hasRole("COMPRADOR")
						.requestMatchers("/proveedores/*/editar").hasAnyRole("COMPRADOR", "ADMINISTRADOR")
						.requestMatchers("/compras/sugerida").hasAnyRole("COMPRADOR", "ADMINISTRADOR")
						.requestMatchers("/compras/nueva").hasRole("COMPRADOR")
						.requestMatchers("/compras/por-autorizar").hasRole("ADMINISTRADOR")
						.requestMatchers("/compras/*/autorizacion").hasRole("ADMINISTRADOR")
						.requestMatchers("/compras/por-recibir").hasAnyRole("ALMACENISTA", "ADMINISTRADOR")
						.requestMatchers("/compras/*/recepcion").hasRole("ALMACENISTA")
						.requestMatchers("/compras").hasAnyRole("COMPRADOR", "ADMINISTRADOR")
						.requestMatchers("/compras/*").hasAnyRole("COMPRADOR", "ADMINISTRADOR", "ALMACENISTA")
						.requestMatchers("/recetas/nueva").hasRole("PANADERO")
						.requestMatchers("/recetas", "/recetas/*").hasAnyRole("PANADERO", "ADMINISTRADOR")
						.requestMatchers("/produccion/nueva").hasRole("PANADERO")
						.requestMatchers("/produccion").hasAnyRole("PANADERO", "ADMINISTRADOR")
						.requestMatchers("/produccion/*").hasAnyRole("PANADERO", "ADMINISTRADOR")
						.requestMatchers("/productos/{id}/precio").hasRole("ADMINISTRADOR")
						.requestMatchers("/productos").hasAnyRole("ADMINISTRADOR", "PANADERO", "CAJERO")
						.requestMatchers("/ventas/nueva").hasRole("CAJERO")
						.requestMatchers("/ventas/pendientes").hasRole("ADMINISTRADOR")
						.requestMatchers("/ventas/{id}/autorizacion").hasRole("ADMINISTRADOR")
						.requestMatchers("/ventas/*/ticket").hasAnyRole("CAJERO", "ADMINISTRADOR")
						.requestMatchers("/ventas", "/ventas/*").hasAnyRole("CAJERO", "ADMINISTRADOR")
						.requestMatchers("/inventario/conteos/nuevo").hasRole("ALMACENISTA")
						.requestMatchers("/inventario/conteos").hasAnyRole("ALMACENISTA", "ADMINISTRADOR")
						.requestMatchers("/inventario/conteos/*").hasAnyRole("ALMACENISTA", "ADMINISTRADOR")
						.requestMatchers("/lotes/calendario").hasAnyRole("ADMINISTRADOR", "ALMACENISTA", "COMPRADOR")
						.requestMatchers("/lotes/vencidos").hasAnyRole("ALMACENISTA", "ADMINISTRADOR")
						.requestMatchers("/lotes/*/trazabilidad").hasAnyRole("ADMINISTRADOR", "ALMACENISTA")
						.requestMatchers("/lotes/*/retiro").hasRole("ALMACENISTA")
						.requestMatchers("/insumos/nuevo").hasAnyRole("ALMACENISTA", "ADMINISTRADOR")
						.requestMatchers("/insumos/*/editar").hasAnyRole("ALMACENISTA", "ADMINISTRADOR")
						.requestMatchers("/insumos/*/kardex").hasAnyRole("ADMINISTRADOR", "ALMACENISTA")
						.requestMatchers("/insumos", "/insumos/*")
								.hasAnyRole("ADMINISTRADOR", "COMPRADOR", "ALMACENISTA", "PANADERO")
						.requestMatchers("/alertas").authenticated()
						.requestMatchers("/buscar").authenticated()
						.requestMatchers("/inventario/valorizado").hasAnyRole("ADMINISTRADOR", "ALMACENISTA")
						.requestMatchers("/inventario/valorizado.csv").hasAnyRole("ADMINISTRADOR", "ALMACENISTA")
						.requestMatchers("/insumos/*/kardex.csv").hasAnyRole("ADMINISTRADOR", "ALMACENISTA")
						.requestMatchers("/compras.csv").hasAnyRole("COMPRADOR", "ADMINISTRADOR")
						.requestMatchers("/ventas.csv").hasAnyRole("CAJERO", "ADMINISTRADOR")
						.requestMatchers("/acceso-denegado").authenticated()
						.anyRequest().authenticated())
				.formLogin(form -> form
						.loginPage("/login")
						.defaultSuccessUrl("/", true)
						.failureUrl("/login?error")
						.permitAll())
				.logout(logout -> logout
						.logoutUrl("/logout")
						.logoutSuccessUrl("/login?logout")
						.permitAll())
				.exceptionHandling(ex -> ex.accessDeniedHandler(accesoDenegadoHandler));
		return http.build();
	}

	@Bean
	public PasswordEncoder passwordEncoder() {
		return new BCryptPasswordEncoder();
	}

}
