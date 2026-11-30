package com.bakerstock;

import java.math.BigDecimal;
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
import com.bakerstock.dominio.Insumo;
import com.bakerstock.dominio.Producto;
import com.bakerstock.dominio.Receta;
import com.bakerstock.dominio.ResultadoAuditoria;
import com.bakerstock.dominio.Rol;
import com.bakerstock.dominio.UnidadBase;
import com.bakerstock.dominio.Usuario;
import com.bakerstock.dominio.Categoria;
import com.bakerstock.repositorio.EventoAuditoriaRepository;
import com.bakerstock.repositorio.InsumoRepository;
import com.bakerstock.repositorio.ProductoRepository;
import com.bakerstock.repositorio.RecetaRepository;
import com.bakerstock.repositorio.UsuarioRepository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class RecetaRegistroTest {

	private static final String CLAVE = "ClaveSegura1*";

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private UsuarioRepository usuarios;

	@Autowired
	private InsumoRepository insumos;

	@Autowired
	private RecetaRepository recetas;

	@Autowired
	private ProductoRepository productos;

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
				.andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl("/"))
				.andReturn();
		return (MockHttpSession) login.getRequest().getSession(false);
	}

	private MockHttpSession iniciarSesion(Rol rol) throws Exception {
		return iniciarSesion(crearUsuario(rol));
	}

	private Insumo insumo(String nombre) {
		Insumo insumo = new Insumo();
		insumo.setNombre(nombre + "-" + UUID.randomUUID());
		insumo.setUnidadBase(UnidadBase.G);
		insumo.setCategoria(Categoria.HARINAS);
		insumo.setStockMinimo(new BigDecimal("1000"));
		insumo.setActivo(true);
		return insumos.save(insumo);
	}

	@Test
	@DisplayName("REQ-BAK-003 el Panadero registra una receta con insumo y rendimiento: se guarda, crea Producto con stock 0 y audita RECETA_CREADA")
	void altaCorrecta() throws Exception {
		String correoPanadero = crearUsuario(Rol.PANADERO);
		MockHttpSession sesion = iniciarSesion(correoPanadero);
		Insumo insumo = insumo("Harina");

		mockMvc.perform(get("/recetas/nueva").session(sesion))
				.andExpect(status().isOk());

		mockMvc.perform(post("/recetas/nueva").session(sesion).with(csrf())
						.param("nombre", "Pan de prueba")
						.param("rendimiento", "10")
						.param("unidadRendimiento", "unidades")
						.param("insumos[0].insumoId", insumo.getId().toString())
						.param("insumos[0].cantidad", "1000"))
				.andExpect(status().is3xxRedirection())
				.andExpect(redirectedUrlPattern("/recetas/*"));

		Receta receta = recetas.findByNombreIgnoreCase("Pan de prueba")
				.flatMap(r -> recetas.findWithInsumosById(r.getId())).orElseThrow();
		assertThat(receta.getNombre()).isEqualTo("Pan de prueba");
		assertThat(receta.getRendimiento()).isEqualByComparingTo("10");
		assertThat(receta.getInsumos()).hasSize(1);
		assertThat(receta.getInsumos().get(0).getCantidad()).isEqualByComparingTo("1000");

		Producto producto = productos.findAll().get(productos.findAll().size() - 1);
		assertThat(producto.getReceta().getId()).isEqualTo(receta.getId());
		assertThat(producto.getStock()).isEqualByComparingTo("0");
		assertThat(producto.getPrecioVenta()).isEqualByComparingTo("0");

		EventoAuditoria evento = auditoria.findByUsuarioCorreoAndAccion(correoPanadero,
				AccionAuditoria.RECETA_CREADA).stream().findFirst().orElseThrow();
		assertThat(evento.getResultado()).isEqualTo(ResultadoAuditoria.OK);
	}

	@Test
	@DisplayName("REQ-BAK-003 una receta sin insumos se rechaza con DATO_INVALIDO")
	void sinInsumos() throws Exception {
		MockHttpSession sesion = iniciarSesion(Rol.PANADERO);
		long antes = recetas.count();

		mockMvc.perform(post("/recetas/nueva").session(sesion).with(csrf())
						.param("nombre", "Receta vacia")
						.param("rendimiento", "10")
						.param("unidadRendimiento", "unidades"))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("Selecciona un insumo para esta fila de la receta")));

		assertThat(recetas.count()).isEqualTo(antes);
	}

	@Test
	@DisplayName("REQ-BAK-003 el mismo insumo repetido en la receta se rechaza con DATO_DUPLICADO")
	void insumoRepetido() throws Exception {
		MockHttpSession sesion = iniciarSesion(Rol.PANADERO);
		Insumo insumo = insumo("Harina");
		long antes = recetas.count();

		mockMvc.perform(post("/recetas/nueva").session(sesion).with(csrf())
						.param("nombre", "Receta repetida")
						.param("rendimiento", "10")
						.param("unidadRendimiento", "unidades")
						.param("insumos[0].insumoId", insumo.getId().toString())
						.param("insumos[0].cantidad", "1000")
						.param("insumos[1].insumoId", insumo.getId().toString())
						.param("insumos[1].cantidad", "500"))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("está repetido en la receta")));

		assertThat(recetas.count()).isEqualTo(antes);
	}

	@Test
	@DisplayName("REQ-BAK-003 una cantidad de insumo menor o igual a cero se rechaza con DATO_INVALIDO")
	void cantidadInvalida() throws Exception {
		MockHttpSession sesion = iniciarSesion(Rol.PANADERO);
		Insumo insumo = insumo("Harina");

		mockMvc.perform(post("/recetas/nueva").session(sesion).with(csrf())
						.param("nombre", "Receta cantidad")
						.param("rendimiento", "10")
						.param("unidadRendimiento", "unidades")
						.param("insumos[0].insumoId", insumo.getId().toString())
						.param("insumos[0].cantidad", "0"))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("La cantidad del insumo debe ser mayor que 0")));
	}

	@Test
	@DisplayName("REQ-BAK-003 un rendimiento menor o igual a cero se rechaza con DATO_INVALIDO")
	void rendimientoInvalido() throws Exception {
		MockHttpSession sesion = iniciarSesion(Rol.PANADERO);
		Insumo insumo = insumo("Harina");

		mockMvc.perform(post("/recetas/nueva").session(sesion).with(csrf())
						.param("nombre", "Receta rendimiento")
						.param("rendimiento", "0")
						.param("unidadRendimiento", "unidades")
						.param("insumos[0].insumoId", insumo.getId().toString())
						.param("insumos[0].cantidad", "1000"))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("El rendimiento debe ser mayor que 0")));
	}

	@Test
	@DisplayName("REQ-BAK-003 un nombre vacío se rechaza con DATO_INVALIDO")
	void nombreVacio() throws Exception {
		MockHttpSession sesion = iniciarSesion(Rol.PANADERO);
		Insumo insumo = insumo("Harina");

		mockMvc.perform(post("/recetas/nueva").session(sesion).with(csrf())
						.param("nombre", "")
						.param("rendimiento", "10")
						.param("unidadRendimiento", "unidades")
						.param("insumos[0].insumoId", insumo.getId().toString())
						.param("insumos[0].cantidad", "1000"))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("El nombre de la receta es obligatorio")));
	}

	@Test
	@DisplayName("REQ-BAK-003 un nombre repetido se rechaza con DATO_DUPLICADO")
	void nombreRepetido() throws Exception {
		MockHttpSession sesion = iniciarSesion(Rol.PANADERO);
		Insumo insumo = insumo("Harina");
		mockMvc.perform(post("/recetas/nueva").session(sesion).with(csrf())
						.param("nombre", "Receta unica")
						.param("rendimiento", "10")
						.param("unidadRendimiento", "unidades")
						.param("insumos[0].insumoId", insumo.getId().toString())
						.param("insumos[0].cantidad", "1000"))
				.andExpect(status().is3xxRedirection());

		mockMvc.perform(post("/recetas/nueva").session(sesion).with(csrf())
						.param("nombre", "Receta unica")
						.param("rendimiento", "10")
						.param("unidadRendimiento", "unidades")
						.param("insumos[0].insumoId", insumo.getId().toString())
						.param("insumos[0].cantidad", "1000"))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("Ya existe una receta llamada")));
	}

	@Test
	@DisplayName("REQ-BAK-003 el Panadero lista y consulta el detalle de sus recetas")
	void listaYDetalle() throws Exception {
		MockHttpSession sesion = iniciarSesion(Rol.PANADERO);
		Insumo insumo = insumo("Harina");
		mockMvc.perform(post("/recetas/nueva").session(sesion).with(csrf())
						.param("nombre", "Receta detalle")
						.param("rendimiento", "10")
						.param("unidadRendimiento", "unidades")
						.param("insumos[0].insumoId", insumo.getId().toString())
						.param("insumos[0].cantidad", "1000"))
				.andExpect(status().is3xxRedirection());

		mockMvc.perform(get("/recetas").session(sesion))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("Receta detalle")));

		Long id = recetas.findAll().get(recetas.findAll().size() - 1).getId();
		mockMvc.perform(get("/recetas/" + id).session(sesion))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString(insumo.getNombre())));
	}

	@Test
	@DisplayName("REQ-BAK-003 el Administrador consulta la lista y el detalle, pero no registra")
	void administradorConsultaPeroNoRegistra() throws Exception {
		MockHttpSession sesionPanadero = iniciarSesion(Rol.PANADERO);
		Insumo insumo = insumo("Harina");
		mockMvc.perform(post("/recetas/nueva").session(sesionPanadero).with(csrf())
						.param("nombre", "Receta admin")
						.param("rendimiento", "10")
						.param("unidadRendimiento", "unidades")
						.param("insumos[0].insumoId", insumo.getId().toString())
						.param("insumos[0].cantidad", "1000"))
				.andExpect(status().is3xxRedirection());

		MockHttpSession sesionAdmin = iniciarSesion(Rol.ADMINISTRADOR);
		mockMvc.perform(get("/recetas").session(sesionAdmin))
				.andExpect(status().isOk());
		Long id = recetas.findAll().get(recetas.findAll().size() - 1).getId();
		mockMvc.perform(get("/recetas/" + id).session(sesionAdmin))
				.andExpect(status().isOk());

		mockMvc.perform(get("/recetas/nueva").session(sesionAdmin))
				.andExpect(status().isForbidden());
		mockMvc.perform(post("/recetas/nueva").session(sesionAdmin).with(csrf())
						.param("nombre", "No deberia")
						.param("rendimiento", "10")
						.param("unidadRendimiento", "unidades")
						.param("insumos[0].insumoId", insumo.getId().toString())
						.param("insumos[0].cantidad", "1000"))
				.andExpect(status().isForbidden());
	}

	@Test
	@DisplayName("REQ-BAK-008 los demás roles reciben 403 en /recetas")
	void rolesNoAutorizados() throws Exception {
		for (Rol rol : List.of(Rol.ALMACENISTA, Rol.COMPRADOR, Rol.CAJERO)) {
			MockHttpSession sesion = iniciarSesion(rol);
			mockMvc.perform(get("/recetas").session(sesion))
					.andExpect(status().isForbidden());
			mockMvc.perform(get("/recetas/nueva").session(sesion))
					.andExpect(status().isForbidden());
		}
	}
}