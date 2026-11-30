package com.bakerstock;

import java.math.BigDecimal;
import java.time.LocalDate;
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
import com.bakerstock.dominio.OrdenCompra;
import com.bakerstock.dominio.Proveedor;
import com.bakerstock.dominio.ResultadoAuditoria;
import com.bakerstock.dominio.Rol;
import com.bakerstock.dominio.UnidadBase;
import com.bakerstock.dominio.Usuario;
import com.bakerstock.dominio.Categoria;
import com.bakerstock.repositorio.EventoAuditoriaRepository;
import com.bakerstock.repositorio.InsumoRepository;
import com.bakerstock.repositorio.OrdenCompraRepository;
import com.bakerstock.repositorio.ProveedorRepository;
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
class OrdenCompraRegistroTest {

	private static final String CLAVE = "ClaveSegura1*";

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private UsuarioRepository usuarios;

	@Autowired
	private ProveedorRepository proveedores;

	@Autowired
	private InsumoRepository insumos;

	@Autowired
	private OrdenCompraRepository ordenes;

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

	private Proveedor proveedor(String sufijo) {
		Proveedor proveedor = new Proveedor();
		proveedor.setNombre("Proveedor " + sufijo);
		proveedor.setNit("90" + UUID.randomUUID().toString().substring(0, 6) + "-" + sufijo);
		proveedor.setTelefono("3000000000");
		proveedor.setActivo(true);
		return proveedores.save(proveedor);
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
	@DisplayName("REQ-BAK-M12 con umbral 0 el Comprador registra una orden con total mayor que 0: se guarda PENDIENTE_AUTORIZACION y se audita ORDEN_COMPRA_CREADA")
	void altaCorrecta() throws Exception {
		String correoComprador = crearUsuario(Rol.COMPRADOR);
		MockHttpSession sesion = iniciarSesion(correoComprador);
		Proveedor proveedor = proveedor("Alta");
		Insumo insumo = insumo("Harina");

		mockMvc.perform(get("/compras/nueva").session(sesion))
				.andExpect(status().isOk());

		MvcResult resultado = mockMvc.perform(post("/compras/nueva").session(sesion).with(csrf())
						.param("proveedorId", proveedor.getId().toString())
						.param("fecha", LocalDate.now().toString())
						.param("detalles[0].insumoId", insumo.getId().toString())
						.param("detalles[0].cantidad", "5000")
						.param("detalles[0].costoUnitario", "3.20"))
				.andExpect(status().is3xxRedirection())
				.andExpect(redirectedUrlPattern("/compras/*"))
				.andReturn();
		String url = resultado.getResponse().getRedirectedUrl();
		Long idOrden = Long.valueOf(url.substring(url.lastIndexOf('/') + 1));
		OrdenCompra ordenGuardada = ordenes.findWithDetallesById(idOrden).orElseThrow();
		assertThat(ordenGuardada.getEstado().name()).isEqualTo("PENDIENTE_AUTORIZACION");
		assertThat(ordenGuardada.getDetalles()).hasSize(1);
		EventoAuditoria evento = auditoria.findByUsuarioCorreoAndAccion(correoComprador,
				AccionAuditoria.ORDEN_COMPRA_CREADA).stream().findFirst().orElseThrow();
		assertThat(evento.getResultado()).isEqualTo(ResultadoAuditoria.OK);
	}

	@Test
	@DisplayName("REQ-BAK-002 la orden sin detalles se rechaza con DATO_INVALIDO y no se guarda")
	void sinDetalles() throws Exception {
		MockHttpSession sesion = iniciarSesion(Rol.COMPRADOR);
		Proveedor proveedor = proveedor("SinDetalle");
		long antes = ordenes.count();

		mockMvc.perform(post("/compras/nueva").session(sesion).with(csrf())
						.param("proveedorId", proveedor.getId().toString())
						.param("fecha", LocalDate.now().toString()))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("Selecciona un insumo para esta fila de la orden")));

		assertThat(ordenes.count()).isEqualTo(antes);
	}

	@Test
	@DisplayName("REQ-BAK-002 el mismo insumo repetido en la orden se rechaza con DATO_DUPLICADO")
	void insumoRepetido() throws Exception {
		MockHttpSession sesion = iniciarSesion(Rol.COMPRADOR);
		Proveedor proveedor = proveedor("Repetido");
		Insumo insumo = insumo("Harina");
		long antes = ordenes.count();

		mockMvc.perform(post("/compras/nueva").session(sesion).with(csrf())
						.param("proveedorId", proveedor.getId().toString())
						.param("fecha", LocalDate.now().toString())
						.param("detalles[0].insumoId", insumo.getId().toString())
						.param("detalles[0].cantidad", "1000")
						.param("detalles[0].costoUnitario", "2.50")
						.param("detalles[1].insumoId", insumo.getId().toString())
						.param("detalles[1].cantidad", "500")
						.param("detalles[1].costoUnitario", "2.50"))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("está repetido en la orden")));

		assertThat(ordenes.count()).isEqualTo(antes);
	}

	@Test
	@DisplayName("REQ-BAK-002 una cantidad menor o igual a cero se rechaza con DATO_INVALIDO")
	void cantidadInvalida() throws Exception {
		MockHttpSession sesion = iniciarSesion(Rol.COMPRADOR);
		Proveedor proveedor = proveedor("Cantidad");
		Insumo insumo = insumo("Harina");

		mockMvc.perform(post("/compras/nueva").session(sesion).with(csrf())
						.param("proveedorId", proveedor.getId().toString())
						.param("fecha", LocalDate.now().toString())
						.param("detalles[0].insumoId", insumo.getId().toString())
						.param("detalles[0].cantidad", "0")
						.param("detalles[0].costoUnitario", "2.50"))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("La cantidad debe ser mayor que 0")));
	}

	@Test
	@DisplayName("REQ-BAK-002 un costo unitario negativo se rechaza con DATO_INVALIDO")
	void costoInvalido() throws Exception {
		MockHttpSession sesion = iniciarSesion(Rol.COMPRADOR);
		Proveedor proveedor = proveedor("Costo");
		Insumo insumo = insumo("Harina");

		mockMvc.perform(post("/compras/nueva").session(sesion).with(csrf())
						.param("proveedorId", proveedor.getId().toString())
						.param("fecha", LocalDate.now().toString())
						.param("detalles[0].insumoId", insumo.getId().toString())
						.param("detalles[0].cantidad", "1000")
						.param("detalles[0].costoUnitario", "-1"))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("El costo unitario no puede ser negativo")));
	}

	@Test
	@DisplayName("REQ-BAK-002 un costo unitario no enviado se rechaza con DATO_INVALIDO")
	void costoObligatorio() throws Exception {
		MockHttpSession sesion = iniciarSesion(Rol.COMPRADOR);
		Proveedor proveedor = proveedor("CostoObligatorio");
		Insumo insumo = insumo("Harina");

		mockMvc.perform(post("/compras/nueva").session(sesion).with(csrf())
						.param("proveedorId", proveedor.getId().toString())
						.param("fecha", LocalDate.now().toString())
						.param("detalles[0].insumoId", insumo.getId().toString())
						.param("detalles[0].cantidad", "1000"))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("El costo unitario es obligatorio")));
	}

	@Test
	@DisplayName("REQ-BAK-002 el Comprador lista y consulta el detalle de sus órdenes")
	void listaYDetalle() throws Exception {
		MockHttpSession sesion = iniciarSesion(Rol.COMPRADOR);
		Proveedor proveedor = proveedor("Lista");
		Insumo insumo = insumo("Harina");

		mockMvc.perform(post("/compras/nueva").session(sesion).with(csrf())
						.param("proveedorId", proveedor.getId().toString())
						.param("fecha", LocalDate.now().toString())
						.param("detalles[0].insumoId", insumo.getId().toString())
						.param("detalles[0].cantidad", "1000")
						.param("detalles[0].costoUnitario", "2.50"))
				.andExpect(status().is3xxRedirection());

		mockMvc.perform(get("/compras").session(sesion))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString(proveedor.getNombre())));

		Long id = ordenes.findAll().get(0).getId();
		OrdenCompra ordenDetalle = ordenes.findWithDetallesById(id).orElseThrow();
		String nombreInsumo = ordenDetalle.getDetalles().get(0).getInsumo().getNombre();
		mockMvc.perform(get("/compras/" + id).session(sesion))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString(nombreInsumo)));
	}

	@Test
	@DisplayName("REQ-BAK-002 el Administrador consulta la lista y el detalle, pero no registra")
	void administradorConsultaPeroNoRegistra() throws Exception {
		MockHttpSession sesionComprador = iniciarSesion(Rol.COMPRADOR);
		Proveedor proveedor = proveedor("Admin");
		Insumo insumo = insumo("Harina");
		mockMvc.perform(post("/compras/nueva").session(sesionComprador).with(csrf())
						.param("proveedorId", proveedor.getId().toString())
						.param("fecha", LocalDate.now().toString())
						.param("detalles[0].insumoId", insumo.getId().toString())
						.param("detalles[0].cantidad", "1000")
						.param("detalles[0].costoUnitario", "2.50"))
				.andExpect(status().is3xxRedirection());

		MockHttpSession sesionAdmin = iniciarSesion(Rol.ADMINISTRADOR);
		mockMvc.perform(get("/compras").session(sesionAdmin))
				.andExpect(status().isOk());
		Long id = ordenes.findAll().get(0).getId();
		mockMvc.perform(get("/compras/" + id).session(sesionAdmin))
				.andExpect(status().isOk());

		mockMvc.perform(get("/compras/nueva").session(sesionAdmin))
				.andExpect(status().isForbidden());
		mockMvc.perform(post("/compras/nueva").session(sesionAdmin).with(csrf())
						.param("proveedorId", proveedor.getId().toString())
						.param("fecha", LocalDate.now().toString())
						.param("detalles[0].insumoId", insumo.getId().toString())
						.param("detalles[0].cantidad", "1000")
						.param("detalles[0].costoUnitario", "2.50"))
				.andExpect(status().isForbidden());
	}

	@Test
	@DisplayName("REQ-BAK-008 los demás roles reciben 403 en /compras")
	void rolesNoAutorizados() throws Exception {
		for (Rol rol : List.of(Rol.ADMINISTRADOR, Rol.ALMACENISTA, Rol.PANADERO, Rol.CAJERO)) {
			// Administrador sí consulta; se prueba aquí solo la creación y el acceso de los no autorizados.
		}
		for (Rol rol : List.of(Rol.ALMACENISTA, Rol.PANADERO, Rol.CAJERO)) {
			MockHttpSession sesion = iniciarSesion(rol);
			mockMvc.perform(get("/compras").session(sesion))
					.andExpect(status().isForbidden());
			mockMvc.perform(get("/compras/nueva").session(sesion))
					.andExpect(status().isForbidden());
		}
	}
}