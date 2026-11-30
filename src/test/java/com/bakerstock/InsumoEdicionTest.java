package com.bakerstock;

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
import com.bakerstock.dominio.Categoria;
import com.bakerstock.dominio.EventoAuditoria;
import com.bakerstock.dominio.Insumo;
import com.bakerstock.dominio.ResultadoAuditoria;
import com.bakerstock.dominio.Rol;
import com.bakerstock.dominio.UnidadBase;
import com.bakerstock.dominio.Usuario;
import com.bakerstock.repositorio.EventoAuditoriaRepository;
import com.bakerstock.repositorio.InsumoRepository;
import com.bakerstock.repositorio.LoteRepository;
import com.bakerstock.repositorio.UsuarioRepository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * REQ-DESC-021: edición de insumos. Decisión del Product Owner: el
 * Administrador también crea y edita (ampliación de la tabla de permisos del
 * Sprint 1).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class InsumoEdicionTest {

	private static final String CLAVE = "ClaveSegura1*";

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private UsuarioRepository usuarios;

	@Autowired
	private InsumoRepository insumos;

	@Autowired
	private LoteRepository lotes;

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

	private Insumo crearInsumo(String nombre, String unidad, String categoria, String minimo) {
		Insumo insumo = new Insumo();
		insumo.setNombre(nombre);
		insumo.setUnidadBase(UnidadBase.valueOf(unidad));
		insumo.setCategoria(Categoria.valueOf(categoria));
		insumo.setStockMinimo(new java.math.BigDecimal(minimo));
		insumo.setActivo(true);
		return insumos.save(insumo);
	}

	@Test
	@DisplayName("REQ-DESC-021.1 el Almacenista edita «Azúcar refinada»: unidad base y stock mínimo cambian al volver a consultar")
	void almacenistaEditaInsumo() throws Exception {
		String nombre = "Azucar blanco-" + UUID.randomUUID();
		Insumo insumo = crearInsumo(nombre, "G", "AZUCARES", "5000");
		String correoAlmacenista = crearUsuario(Rol.ALMACENISTA);
		MockHttpSession sesion = iniciarSesion(correoAlmacenista);

		mockMvc.perform(get("/insumos/{id}/editar", insumo.getId()).session(sesion))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString(nombre)));

		mockMvc.perform(post("/insumos/{id}/editar", insumo.getId()).session(sesion).with(csrf())
						.param("nombre", nombre)
						.param("unidadBase", "ML")
						.param("categoria", "AZUCARES")
						.param("stockMinimo", "800"))
				.andExpect(status().is3xxRedirection())
				.andExpect(redirectedUrl("/insumos/" + insumo.getId()));

		Insumo guardado = insumos.findById(insumo.getId()).orElseThrow();
		assertThat(guardado.getNombre()).isEqualTo(nombre);
		assertThat(guardado.getUnidadBase()).isEqualTo(UnidadBase.ML);
		assertThat(guardado.getStockMinimo()).isEqualByComparingTo("800");

		EventoAuditoria evento = auditoria
				.findByUsuarioCorreoAndAccion(correoAlmacenista, AccionAuditoria.INSUMO_EDITADO)
				.stream().findFirst().orElseThrow();
		assertThat(evento.getResultado()).isEqualTo(ResultadoAuditoria.OK);
		assertThat(evento.getDetalle()).isEqualTo(nombre);
	}

	@Test
	@DisplayName("REQ-DESC-021.2 el Administrador edita el stock mínimo de «Mantequilla» y queda auditado con INSUMO_EDITADO")
	void administradorEditaInsumo() throws Exception {
		String nombre = "Mantequilla editable-" + UUID.randomUUID();
		Insumo insumo = crearInsumo(nombre, "G", "GRASAS", "2000");
		String correoAdmin = crearUsuario(Rol.ADMINISTRADOR);
		MockHttpSession sesion = iniciarSesion(correoAdmin);

		mockMvc.perform(post("/insumos/{id}/editar", insumo.getId()).session(sesion).with(csrf())
						.param("nombre", nombre)
						.param("unidadBase", "G")
						.param("categoria", "GRASAS")
						.param("stockMinimo", "3000"))
				.andExpect(status().is3xxRedirection())
				.andExpect(redirectedUrl("/insumos/" + insumo.getId()));

		assertThat(insumos.findById(insumo.getId()).orElseThrow().getStockMinimo())
				.isEqualByComparingTo("3000");

		EventoAuditoria evento = auditoria
				.findByUsuarioCorreoAndAccion(correoAdmin, AccionAuditoria.INSUMO_EDITADO)
				.stream().findFirst().orElseThrow();
		assertThat(evento.getResultado()).isEqualTo(ResultadoAuditoria.OK);
	}

	@Test
	@DisplayName("REQ-DESC-021.3 editar con el nombre de otro insumo: rechaza con DATO_DUPLICADO y no cambia el nombre")
	void nombreDuplicadoAlEditar() throws Exception {
		String otro = "Harina de trigo edicion-" + UUID.randomUUID();
		crearInsumo(otro, "G", "HARINAS", "1000");
		Insumo insumo = crearInsumo("Leche entera edicion-" + UUID.randomUUID(), "ML", "LACTEOS_Y_HUEVOS", "6000");
		MockHttpSession sesion = iniciarSesion(Rol.ALMACENISTA);
		long antes = insumos.count();

		mockMvc.perform(post("/insumos/{id}/editar", insumo.getId()).session(sesion).with(csrf())
						.param("nombre", otro)
						.param("unidadBase", "ML")
						.param("categoria", "LACTEOS_Y_HUEVOS")
						.param("stockMinimo", "6000"))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("Ya existe un insumo llamado")));

		assertThat(insumos.count()).isEqualTo(antes);
		assertThat(insumos.findById(insumo.getId()).orElseThrow().getNombre()).isNotEqualTo(otro);
	}

	@Test
	@DisplayName("REQ-DESC-021.4 editar con stock mínimo −1: rechaza con DATO_INVALIDO y conserva 1000")
	void stockMinimoNegativoAlEditar() throws Exception {
		Insumo insumo = crearInsumo("Levadura seca edicion-" + UUID.randomUUID(), "G",
				"LEVADURAS_Y_AGENTES", "1000");
		MockHttpSession sesion = iniciarSesion(Rol.ALMACENISTA);

		mockMvc.perform(post("/insumos/{id}/editar", insumo.getId()).session(sesion).with(csrf())
						.param("nombre", insumo.getNombre())
						.param("unidadBase", "G")
						.param("categoria", "LEVADURAS_Y_AGENTES")
						.param("stockMinimo", "-1"))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("El stock mínimo no puede ser negativo")));

		assertThat(insumos.findById(insumo.getId()).orElseThrow().getStockMinimo())
				.isEqualByComparingTo("1000");
	}

	@Test
	@DisplayName("REQ-DESC-021.5 editar un insumo no crea ni modifica lotes")
	void edicionNoCreaLotes() throws Exception {
		String nombre = "Bolsa de papel edicion-" + UUID.randomUUID();
		Insumo insumo = crearInsumo(nombre, "UNIDAD", "EMPAQUES", "200");
		MockHttpSession sesion = iniciarSesion(Rol.ALMACENISTA);
		long antes = lotes.count();

		mockMvc.perform(post("/insumos/{id}/editar", insumo.getId()).session(sesion).with(csrf())
						.param("nombre", nombre)
						.param("unidadBase", "UNIDAD")
						.param("categoria", "EMPAQUES")
						.param("stockMinimo", "250"))
				.andExpect(status().is3xxRedirection());

		assertThat(lotes.count()).isEqualTo(antes);
		assertThat(insumos.findById(insumo.getId()).orElseThrow().getStockMinimo())
				.isEqualByComparingTo("250");
	}

}
