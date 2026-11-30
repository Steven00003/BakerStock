package com.bakerstock;

import java.lang.reflect.Field;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.bakerstock.dominio.AccionAuditoria;
import com.bakerstock.dominio.EventoAuditoria;
import com.bakerstock.dominio.ResultadoAuditoria;
import com.bakerstock.dominio.Rol;
import com.bakerstock.dominio.Usuario;
import com.bakerstock.repositorio.EventoAuditoriaRepository;
import com.bakerstock.repositorio.UsuarioRepository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuditoriaVisorTest {

	private static final String CLAVE = "ClaveSegura1*";

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private UsuarioRepository usuarios;

	@Autowired
	private EventoAuditoriaRepository auditoria;

	@Autowired
	private PasswordEncoder encoder;

	private String crearUsuario(Rol rol) {
		Usuario usuario = new Usuario();
		usuario.setNombre(rol.name());
		usuario.setCorreo(rol.name().toLowerCase() + "-" + UUID.randomUUID() + "@bakerstock.test");
		usuario.setContrasenaHash(encoder.encode(CLAVE));
		usuario.setRol(rol);
		usuario.setActivo(true);
		return usuarios.save(usuario).getCorreo();
	}

	private MockHttpSession iniciarSesion(String correo) throws Exception {
		MvcResult login = mockMvc.perform(formLogin().user(correo).password(CLAVE))
				.andExpect(redirectedUrl("/"))
				.andReturn();
		return (MockHttpSession) login.getRequest().getSession(false);
	}

	private MockHttpSession iniciarSesion(Rol rol) throws Exception {
		return iniciarSesion(crearUsuario(rol));
	}

	private EventoAuditoria evento(String correo, AccionAuditoria accion, LocalDate fecha, String detalle) {
		EventoAuditoria evento = EventoAuditoria.registrar(correo, accion, ResultadoAuditoria.OK, detalle);
		try {
			Field campo = EventoAuditoria.class.getDeclaredField("fechaHora");
			campo.setAccessible(true);
			campo.set(evento, fecha.atTime(LocalTime.now()));
		} catch (ReflectiveOperationException e) {
			throw new RuntimeException(e);
		}
		return auditoria.save(evento);
	}

	@Test
	@DisplayName("MEJ-01 el Administrador consulta el visor de auditoría")
	void accesoAdministrador() throws Exception {
		MockHttpSession sesion = iniciarSesion(Rol.ADMINISTRADOR);
		mockMvc.perform(get("/auditoria").session(sesion))
				.andExpect(status().isOk());
	}

	@Test
	@DisplayName("MEJ-01 los demás roles reciben 403 en /auditoria")
	void rolesNoAutorizados() throws Exception {
		for (Rol rol : List.of(Rol.COMPRADOR, Rol.ALMACENISTA, Rol.PANADERO, Rol.CAJERO)) {
			MockHttpSession sesion = iniciarSesion(rol);
			mockMvc.perform(get("/auditoria").session(sesion))
					.andExpect(status().isForbidden());
		}
	}

	@Test
	@DisplayName("MEJ-01 el filtro por usuario muestra solo los eventos de ese usuario")
	void filtroPorUsuario() throws Exception {
		String correoA = crearUsuario(Rol.COMPRADOR);
		String correoB = crearUsuario(Rol.COMPRADOR);
		evento(correoA, AccionAuditoria.LOGIN_OK, LocalDate.now(), "evento A");
		evento(correoB, AccionAuditoria.LOGIN_OK, LocalDate.now(), "evento B");

		MockHttpSession sesion = iniciarSesion(Rol.ADMINISTRADOR);
		mockMvc.perform(get("/auditoria").session(sesion).param("usuario", correoA))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("evento A")))
				.andExpect(content().string(not(containsString("evento B"))));
	}

	@Test
	@DisplayName("MEJ-01 el filtro por acción muestra solo los eventos de esa acción")
	void filtroPorAccion() throws Exception {
		String correo = crearUsuario(Rol.COMPRADOR);
		evento(correo, AccionAuditoria.USUARIO_CREADO, LocalDate.now(), "evento accion ok");
		evento(correo, AccionAuditoria.LOGOUT, LocalDate.now(), "evento otra accion");

		MockHttpSession sesion = iniciarSesion(Rol.ADMINISTRADOR);
		mockMvc.perform(get("/auditoria").session(sesion).param("accion", "USUARIO_CREADO"))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("evento accion ok")))
				.andExpect(content().string(not(containsString("evento otra accion"))));
	}

	@Test
	@DisplayName("MEJ-01 el rango de fechas es inclusivo en ambos extremos")
	void rangoInclusivo() throws Exception {
		String correo = crearUsuario(Rol.COMPRADOR);
		LocalDate base = LocalDate.now().minusDays(10);
		evento(correo, AccionAuditoria.LOGIN_OK, base.minusDays(1), "ayer");
		evento(correo, AccionAuditoria.LOGIN_OK, base, "hoy");
		evento(correo, AccionAuditoria.LOGIN_OK, base.plusDays(1), "manana");

		MockHttpSession sesion = iniciarSesion(Rol.ADMINISTRADOR);
		mockMvc.perform(get("/auditoria").session(sesion)
						.param("desde", base.minusDays(1).toString())
						.param("hasta", base.toString()))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("ayer")))
				.andExpect(content().string(containsString("hoy")))
				.andExpect(content().string(not(containsString("manana"))));
	}

	@Test
	@DisplayName("MEJ-01 la paginación conserva los filtros al cambiar de página")
	void paginacionConservaFiltros() throws Exception {
		String correo = crearUsuario(Rol.COMPRADOR);
		for (int i = 0; i < 30; i++) {
			evento(correo, AccionAuditoria.LOGIN_OK, LocalDate.now().minusDays(1), "evento " + i);
		}
		String otroCorreo = crearUsuario(Rol.COMPRADOR);
		evento(otroCorreo, AccionAuditoria.LOGIN_OK, LocalDate.now().minusDays(1), "evento otro");

		MockHttpSession sesion = iniciarSesion(Rol.ADMINISTRADOR);
		mockMvc.perform(get("/auditoria").session(sesion)
						.param("usuario", correo)
						.param("page", "1"))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("evento 0")))
				.andExpect(content().string(not(containsString("evento otro"))));
	}

	@Test
	@DisplayName("MEJ-01 un rango inválido muestra un mensaje claro y no consulta")
	void rangoInvalido() throws Exception {
		MockHttpSession sesion = iniciarSesion(Rol.ADMINISTRADOR);
		mockMvc.perform(get("/auditoria").session(sesion)
						.param("desde", LocalDate.now().toString())
						.param("hasta", LocalDate.now().minusDays(1).toString()))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("La fecha «Desde» no puede ser posterior a «Hasta».")));
	}

	@Test
	@DisplayName("MEJ-01 estado vacío amable si no hay eventos")
	void estadoVacio() throws Exception {
		MockHttpSession sesion = iniciarSesion(Rol.ADMINISTRADOR);
		mockMvc.perform(get("/auditoria").session(sesion)
						.param("desde", LocalDate.now().plusYears(10).toString())
						.param("hasta", LocalDate.now().plusYears(10).toString()))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("No hay eventos")));
	}

	@Test
	@DisplayName("MEJ-01 no se muestran contraseñas ni hashes en el detalle")
	void sinDatosSensibles() throws Exception {
		String correo = crearUsuario(Rol.COMPRADOR);
		evento(correo, AccionAuditoria.LOGIN_OK, LocalDate.now(), "operación normal");

		MockHttpSession sesion = iniciarSesion(Rol.ADMINISTRADOR);
		mockMvc.perform(get("/auditoria").session(sesion))
				.andExpect(status().isOk())
				.andExpect(content().string(not(containsString(CLAVE))))
				.andExpect(content().string(not(containsString("$2a$"))));
	}
}