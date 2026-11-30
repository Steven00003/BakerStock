package com.bakerstock;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.data.domain.Pageable;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.bakerstock.dominio.AccionAuditoria;
import com.bakerstock.dominio.Categoria;
import com.bakerstock.dominio.EstadoOrdenCompra;
import com.bakerstock.dominio.EventoAuditoria;
import com.bakerstock.dominio.Insumo;
import com.bakerstock.dominio.OrdenCompra;
import com.bakerstock.dominio.Proveedor;
import com.bakerstock.dominio.Rol;
import com.bakerstock.dominio.UnidadBase;
import com.bakerstock.dominio.Usuario;
import com.bakerstock.repositorio.EventoAuditoriaRepository;
import com.bakerstock.repositorio.InsumoRepository;
import com.bakerstock.repositorio.LoteRepository;
import com.bakerstock.repositorio.MovimientoInventarioRepository;
import com.bakerstock.repositorio.OrdenCompraRepository;
import com.bakerstock.repositorio.ProveedorRepository;
import com.bakerstock.repositorio.UsuarioRepository;
import com.bakerstock.web.OrdenCompraController;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class OrdenCompraAutorizacionTest {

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
	private LoteRepository lotes;
	@Autowired
	private MovimientoInventarioRepository movimientos;
	@Autowired
	private EventoAuditoriaRepository auditoria;
	@Autowired
	private PasswordEncoder encoder;
	@Autowired
	private OrdenCompraController controlador;

	@AfterEach
	void restaurarUmbral() {
		ReflectionTestUtils.setField(controlador, "montoSinAutorizacion", 0);
	}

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

	private Proveedor proveedor() {
		Proveedor proveedor = new Proveedor();
		proveedor.setNombre("Proveedor autorización " + UUID.randomUUID());
		proveedor.setNit("90" + UUID.randomUUID().toString().substring(0, 6) + "-A");
		proveedor.setTelefono("3000000000");
		proveedor.setActivo(true);
		return proveedores.save(proveedor);
	}

	private Insumo insumo() {
		Insumo insumo = new Insumo();
		insumo.setNombre("Harina autorización " + UUID.randomUUID());
		insumo.setUnidadBase(UnidadBase.G);
		insumo.setCategoria(Categoria.HARINAS);
		insumo.setStockMinimo(new BigDecimal("1000"));
		insumo.setActivo(true);
		return insumos.save(insumo);
	}

	private Long crearOrden(MockHttpSession sesionComprador, Insumo insumo, String cantidad, String costo)
			throws Exception {
		MvcResult resultado = mockMvc.perform(post("/compras/nueva").session(sesionComprador).with(csrf())
						.param("proveedorId", proveedor().getId().toString())
						.param("fecha", LocalDate.now().toString())
						.param("detalles[0].insumoId", insumo.getId().toString())
						.param("detalles[0].cantidad", cantidad)
						.param("detalles[0].costoUnitario", costo))
				.andExpect(status().is3xxRedirection())
				.andReturn();
		String url = resultado.getResponse().getRedirectedUrl();
		return Long.valueOf(url.substring(url.lastIndexOf('/') + 1));
	}

	private void autorizar(MockHttpSession sesionAdmin, Long id, String decision, String motivo) throws Exception {
		var peticion = post("/compras/" + id + "/autorizacion").session(sesionAdmin).with(csrf())
				.param("decision", decision);
		if (motivo != null) {
			peticion.param("motivo", motivo);
		}
		mockMvc.perform(peticion).andExpect(status().is3xxRedirection());
	}

	private long totalEventos(AccionAuditoria accion) {
		return auditoria.buscar(null, accion, null, null, Pageable.unpaged()).getTotalElements();
	}

	@Test
	@DisplayName("REQ-BAK-M12 con umbral 0 toda orden con total mayor que 0 queda PENDIENTE_AUTORIZACION")
	void pendientePorDefecto() throws Exception {
		MockHttpSession comprador = iniciarSesion(Rol.COMPRADOR);
		Long id = crearOrden(comprador, insumo(), "5000", "3.20");
		OrdenCompra orden = ordenes.findWithDetallesById(id).orElseThrow();
		assertThat(orden.getEstado()).isEqualTo(EstadoOrdenCompra.PENDIENTE_AUTORIZACION);
		assertThat(orden.getMontoTotal()).isEqualByComparingTo("16000");
	}

	@Test
	@DisplayName("REQ-BAK-M12 monto exactamente igual al umbral queda AUTORIZADA")
	void montoIgualUmbral() throws Exception {
		ReflectionTestUtils.setField(controlador, "montoSinAutorizacion", 16000);
		Long id = crearOrden(iniciarSesion(Rol.COMPRADOR), insumo(), "5000", "3.20");
		assertThat(ordenes.findById(id).orElseThrow().getEstado()).isEqualTo(EstadoOrdenCompra.AUTORIZADA);
	}

	@Test
	@DisplayName("REQ-BAK-M12 monto menor que un umbral configurado queda AUTORIZADA")
	void montoMenorQueUmbral() throws Exception {
		ReflectionTestUtils.setField(controlador, "montoSinAutorizacion", 20000);
		Long id = crearOrden(iniciarSesion(Rol.COMPRADOR), insumo(), "5000", "3.20");
		assertThat(ordenes.findById(id).orElseThrow().getEstado()).isEqualTo(EstadoOrdenCompra.AUTORIZADA);
	}

	@Test
	@DisplayName("REQ-BAK-M12 el Administrador autoriza una orden pendiente y queda registrado el decididor")
	void autorizarOrden() throws Exception {
		Long id = crearOrden(iniciarSesion(Rol.COMPRADOR), insumo(), "5000", "3.20");
		String correoAdmin = crearUsuario(Rol.ADMINISTRADOR);
		MockHttpSession admin = iniciarSesion(correoAdmin);
		autorizar(admin, id, "AUTORIZAR", null);
		OrdenCompra orden = ordenes.findWithDetallesById(id).orElseThrow();
		assertThat(orden.getEstado()).isEqualTo(EstadoOrdenCompra.AUTORIZADA);
		assertThat(orden.getDecididaPor().getId()).isEqualTo(usuarios.findByCorreoIgnoreCase(correoAdmin).orElseThrow().getId());
		assertThat(orden.getFechaDecision()).isNotNull();
		assertThat(auditoria.findByUsuarioCorreoAndAccion(correoAdmin, AccionAuditoria.ORDEN_COMPRA_AUTORIZADA))
				.isNotEmpty();
	}

	@Test
	@DisplayName("REQ-BAK-M12 el Administrador rechaza con motivo y el motivo se conserva")
	void rechazarConMotivo() throws Exception {
		Long id = crearOrden(iniciarSesion(Rol.COMPRADOR), insumo(), "5000", "3.20");
		autorizar(iniciarSesion(Rol.ADMINISTRADOR), id, "RECHAZAR", "Presupuesto agotado");
		OrdenCompra orden = ordenes.findWithDetallesById(id).orElseThrow();
		assertThat(orden.getEstado()).isEqualTo(EstadoOrdenCompra.RECHAZADA);
		assertThat(orden.getMotivoRechazo()).isEqualTo("Presupuesto agotado");
	}

	@Test
	@DisplayName("REQ-BAK-M12 rechazar sin motivo devuelve un mensaje específico y no cambia el estado")
	void rechazarSinMotivo() throws Exception {
		Long id = crearOrden(iniciarSesion(Rol.COMPRADOR), insumo(), "5000", "3.20");
		MockHttpSession admin = iniciarSesion(Rol.ADMINISTRADOR);
		long eventosAntes = totalEventos(AccionAuditoria.ORDEN_COMPRA_RECHAZADA);

		mockMvc.perform(post("/compras/" + id + "/autorizacion").session(admin).with(csrf())
						.param("decision", "RECHAZAR").param("motivo", "   "))
				.andExpect(status().isOk())
				.andExpect(view().name("compras/por-autorizar"))
				.andExpect(model().attribute("error", containsString("Para rechazar la orden escribe el motivo")));

		assertThat(ordenes.findById(id).orElseThrow().getEstado()).isEqualTo(EstadoOrdenCompra.PENDIENTE_AUTORIZACION);
		assertThat(totalEventos(AccionAuditoria.ORDEN_COMPRA_RECHAZADA)).isEqualTo(eventosAntes);
	}

	@Test
	@DisplayName("REQ-BAK-M12 una orden decidida dos veces se rechaza y no genera otra decisión")
	void decidirDosVeces() throws Exception {
		Long id = crearOrden(iniciarSesion(Rol.COMPRADOR), insumo(), "5000", "3.20");
		MockHttpSession admin = iniciarSesion(Rol.ADMINISTRADOR);
		autorizar(admin, id, "AUTORIZAR", null);
		long eventosAntes = totalEventos(AccionAuditoria.ORDEN_COMPRA_AUTORIZADA);
		mockMvc.perform(post("/compras/" + id + "/autorizacion").session(admin).with(csrf())
						.param("decision", "RECHAZAR").param("motivo", "Cambio de parecer"))
				.andExpect(status().isBadRequest());
		assertThat(ordenes.findById(id).orElseThrow().getEstado()).isEqualTo(EstadoOrdenCompra.AUTORIZADA);
		assertThat(totalEventos(AccionAuditoria.ORDEN_COMPRA_AUTORIZADA)).isEqualTo(eventosAntes);
	}

	@Test
	@DisplayName("REQ-BAK-M12 una orden rechazada no se puede recibir ni autorizar")
	void rechazadaBloqueada() throws Exception {
		Long id = crearOrden(iniciarSesion(Rol.COMPRADOR), insumo(), "5000", "3.20");
		MockHttpSession admin = iniciarSesion(Rol.ADMINISTRADOR);
		autorizar(admin, id, "RECHAZAR", "Proveedor sin cupo");

		mockMvc.perform(post("/compras/" + id + "/recepcion").session(iniciarSesion(Rol.ALMACENISTA)).with(csrf())
						.param("detalles[0].cantidad", "5000")
						.param("detalles[0].costoUnitario", "3.20")
						.param("detalles[0].fechaVencimiento", LocalDate.now().plusDays(30).toString()))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("Esta orden fue rechazada y no se puede recibir")));
		mockMvc.perform(post("/compras/" + id + "/autorizacion").session(admin).with(csrf())
						.param("decision", "AUTORIZAR"))
				.andExpect(status().isBadRequest());
		assertThat(ordenes.findById(id).orElseThrow().getEstado()).isEqualTo(EstadoOrdenCompra.RECHAZADA);
	}

	@Test
	@DisplayName("REQ-BAK-M12 una orden pendiente no se puede recibir")
	void pendienteNoRecibible() throws Exception {
		Long id = crearOrden(iniciarSesion(Rol.COMPRADOR), insumo(), "5000", "3.20");
		long lotesAntes = lotes.count();
		mockMvc.perform(post("/compras/" + id + "/recepcion").session(iniciarSesion(Rol.ALMACENISTA)).with(csrf())
						.param("detalles[0].cantidad", "5000")
						.param("detalles[0].costoUnitario", "3.20")
						.param("detalles[0].fechaVencimiento", LocalDate.now().plusDays(30).toString()))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("Esta orden aún no está autorizada")));
		assertThat(lotes.count()).isEqualTo(lotesAntes);
		assertThat(ordenes.findById(id).orElseThrow().getEstado()).isEqualTo(EstadoOrdenCompra.PENDIENTE_AUTORIZACION);
	}

	@Test
	@DisplayName("REQ-BAK-M12 flujo completo crear, autorizar y recibir con lotes y stock")
	void flujoCompleto() throws Exception {
		Insumo insumo = insumo();
		Long id = crearOrden(iniciarSesion(Rol.COMPRADOR), insumo, "5000", "3.20");
		long lotesAntes = lotes.count();
		long movimientosAntes = movimientos.count();
		autorizar(iniciarSesion(Rol.ADMINISTRADOR), id, "AUTORIZAR", null);
		LocalDate vencimiento = LocalDate.now().plusDays(30);

		mockMvc.perform(post("/compras/" + id + "/recepcion").session(iniciarSesion(Rol.ALMACENISTA)).with(csrf())
						.param("detalles[0].cantidad", "5000")
						.param("detalles[0].costoUnitario", "3.20")
						.param("detalles[0].fechaVencimiento", vencimiento.toString()))
				.andExpect(status().is3xxRedirection())
				.andExpect(redirectedUrlPattern("/compras/*"));

		assertThat(ordenes.findById(id).orElseThrow().getEstado()).isEqualTo(EstadoOrdenCompra.RECIBIDA);
		assertThat(lotes.count()).isEqualTo(lotesAntes + 1);
		assertThat(movimientos.count()).isEqualTo(movimientosAntes + 1);
		assertThat(insumos.findWithLotesById(insumo.getId()).orElseThrow().stockTotal())
				.isEqualByComparingTo("5000");
	}

	@Test
	@DisplayName("REQ-BAK-M12 contadores del menú y la campana cambian por rol")
	void contadoresPorRol() throws Exception {
		Insumo insumo = insumo();
		MockHttpSession admin = iniciarSesion(Rol.ADMINISTRADOR);
		MockHttpSession almacenista = iniciarSesion(Rol.ALMACENISTA);
		MvcResult antesAdmin = mockMvc.perform(get("/").session(admin)).andExpect(status().isOk()).andReturn();
		MvcResult antesAlmacenista = mockMvc.perform(get("/").session(almacenista)).andExpect(status().isOk()).andReturn();
		long pendientesAntes = ((Number) antesAdmin.getModelAndView().getModel().get("ordenesPendientesCount")).longValue();
		long alertasAdminAntes = ((Number) antesAdmin.getModelAndView().getModel().get("alertasCount")).longValue();
		long porRecibirAntes = ((Number) antesAlmacenista.getModelAndView().getModel().get("ordenesPorRecibirCount")).longValue();

		Long id = crearOrden(iniciarSesion(Rol.COMPRADOR), insumo, "5000", "3.20");
		MvcResult despuesPendiente = mockMvc.perform(get("/").session(admin)).andExpect(status().isOk()).andReturn();
		assertThat(((Number) despuesPendiente.getModelAndView().getModel().get("ordenesPendientesCount")).longValue())
				.isEqualTo(pendientesAntes + 1);
		assertThat(((Number) despuesPendiente.getModelAndView().getModel().get("alertasCount")).longValue())
				.isEqualTo(alertasAdminAntes + 1);
		assertThat(despuesPendiente.getResponse().getContentAsString()).contains("Órdenes por autorizar");

		autorizar(iniciarSesion(Rol.ADMINISTRADOR), id, "AUTORIZAR", null);
		MvcResult despuesAutorizada = mockMvc.perform(get("/").session(almacenista)).andExpect(status().isOk()).andReturn();
		assertThat(((Number) despuesAutorizada.getModelAndView().getModel().get("ordenesPorRecibirCount")).longValue())
				.isEqualTo(porRecibirAntes + 1);
		assertThat(despuesAutorizada.getResponse().getContentAsString()).contains("Órdenes por recibir");

		MvcResult cajero = mockMvc.perform(get("/").session(iniciarSesion(Rol.CAJERO))).andExpect(status().isOk()).andReturn();
		assertThat(((Number) cajero.getModelAndView().getModel().get("ordenesPendientesCount")).longValue()).isZero();
		assertThat(cajero.getResponse().getContentAsString()).doesNotContain("Órdenes por autorizar", "Órdenes por recibir");
	}

	@Test
	@DisplayName("REQ-BAK-M12 accesos por rol: Comprador crea, Administrador decide, Almacenista recibe y los demás 403")
	void accesosPorRol() throws Exception {
		MockHttpSession comprador = iniciarSesion(Rol.COMPRADOR);
		Long id = crearOrden(comprador, insumo(), "5000", "3.20");
		mockMvc.perform(get("/compras/nueva").session(comprador)).andExpect(status().isOk());
		MockHttpSession admin = iniciarSesion(Rol.ADMINISTRADOR);
		mockMvc.perform(get("/compras/por-autorizar").session(admin)).andExpect(status().isOk());
		autorizar(admin, id, "AUTORIZAR", null);
		MockHttpSession almacenista = iniciarSesion(Rol.ALMACENISTA);
		mockMvc.perform(get("/compras/por-recibir").session(almacenista)).andExpect(status().isOk());
		mockMvc.perform(get("/compras/" + id + "/recepcion").session(almacenista)).andExpect(status().isOk());

		for (Rol rol : new Rol[] { Rol.CAJERO, Rol.PANADERO }) {
			MockHttpSession sesion = iniciarSesion(rol);
			mockMvc.perform(get("/compras/nueva").session(sesion)).andExpect(status().isForbidden());
			mockMvc.perform(get("/compras/por-autorizar").session(sesion)).andExpect(status().isForbidden());
			mockMvc.perform(get("/compras/por-recibir").session(sesion)).andExpect(status().isForbidden());
			mockMvc.perform(post("/compras/" + id + "/autorizacion").session(sesion).with(csrf())
					.param("decision", "AUTORIZAR")).andExpect(status().isForbidden());
			mockMvc.perform(post("/compras/" + id + "/recepcion").session(sesion).with(csrf())
					.param("detalles[0].cantidad", "1")).andExpect(status().isForbidden());
		}
		assertThat(ordenes.findById(id).orElseThrow().getEstado()).isEqualTo(EstadoOrdenCompra.AUTORIZADA);
	}
}
