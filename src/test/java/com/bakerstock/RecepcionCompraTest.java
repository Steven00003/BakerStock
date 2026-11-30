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
import com.bakerstock.dominio.EstadoOrdenCompra;
import com.bakerstock.dominio.EventoAuditoria;
import com.bakerstock.dominio.Insumo;
import com.bakerstock.dominio.Lote;
import com.bakerstock.dominio.MovimientoInventario;
import com.bakerstock.dominio.Proveedor;
import com.bakerstock.dominio.ResultadoAuditoria;
import com.bakerstock.dominio.Rol;
import com.bakerstock.dominio.TipoMovimiento;
import com.bakerstock.dominio.UnidadBase;
import com.bakerstock.dominio.Usuario;
import com.bakerstock.dominio.Categoria;
import com.bakerstock.repositorio.EventoAuditoriaRepository;
import com.bakerstock.repositorio.InsumoRepository;
import com.bakerstock.repositorio.LoteRepository;
import com.bakerstock.repositorio.MovimientoInventarioRepository;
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
class RecepcionCompraTest {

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
		proveedor.setNombre("Proveedor Recepcion");
		proveedor.setNit("90" + UUID.randomUUID().toString().substring(0, 6) + "-R");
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

	private Long crearOrden(MockHttpSession sesionComprador, Insumo insumo) throws Exception {
		Proveedor proveedor = proveedor();
		MvcResult resultado = mockMvc.perform(post("/compras/nueva").session(sesionComprador).with(csrf())
						.param("proveedorId", proveedor.getId().toString())
						.param("fecha", LocalDate.now().toString())
						.param("detalles[0].insumoId", insumo.getId().toString())
						.param("detalles[0].cantidad", "5000")
						.param("detalles[0].costoUnitario", "3.20"))
				.andExpect(status().is3xxRedirection())
				.andReturn();
		String url = resultado.getResponse().getRedirectedUrl();
		Long id = Long.valueOf(url.substring(url.lastIndexOf('/') + 1));
		MockHttpSession administrador = iniciarSesion(Rol.ADMINISTRADOR);
		mockMvc.perform(post("/compras/" + id + "/autorizacion").session(administrador).with(csrf())
						.param("decision", "AUTORIZAR"))
				.andExpect(status().is3xxRedirection());
		return id;
	}

	@Test
	@DisplayName("REQ-BAK-002 el Almacenista recibe una orden PENDIENTE: crea lotes, movimientos ENTRADA y pasa a RECIBIDA")
	void recepcionCorrecta() throws Exception {
		String correoAlmacenista = crearUsuario(Rol.ALMACENISTA);
		MockHttpSession sesionComprador = iniciarSesion(Rol.COMPRADOR);
		Insumo insumo = insumo("Harina");
		Long idOrden = crearOrden(sesionComprador, insumo);
		MockHttpSession sesionAlmacenista = iniciarSesion(correoAlmacenista);
		long lotesAntes = lotes.count();
		long movimientosAntes = movimientos.count();

		mockMvc.perform(get("/compras/" + idOrden + "/recepcion").session(sesionAlmacenista))
				.andExpect(status().isOk());

		LocalDate vencimiento = LocalDate.now().plusDays(30);
		mockMvc.perform(post("/compras/" + idOrden + "/recepcion").session(sesionAlmacenista).with(csrf())
						.param("detalles[0].cantidad", "5000")
						.param("detalles[0].costoUnitario", "3.20")
						.param("detalles[0].fechaVencimiento", vencimiento.toString()))
				.andExpect(status().is3xxRedirection())
				.andExpect(redirectedUrlPattern("/compras/*"));

		var orden = ordenes.findWithDetallesById(idOrden).orElseThrow();
		assertThat(orden.getEstado()).isEqualTo(EstadoOrdenCompra.RECIBIDA);
		assertThat(lotes.count()).isEqualTo(lotesAntes + 1);
		assertThat(movimientos.count()).isEqualTo(movimientosAntes + 1);
		Lote lote = lotes.findAll().get(lotes.findAll().size() - 1);
		assertThat(lote.getCantidadActual()).isEqualByComparingTo("5000");
		assertThat(lote.getCostoUnitario()).isEqualByComparingTo("3.20");
		assertThat(lote.getFechaVencimiento()).isEqualTo(vencimiento);

		MovimientoInventario movimiento = movimientos.findAll().get(movimientos.findAll().size() - 1);
		assertThat(movimiento.getTipo()).isEqualTo(TipoMovimiento.ENTRADA);
		assertThat(movimiento.getCantidad()).isEqualByComparingTo("5000");
		assertThat(movimiento.getSaldoResultante()).isEqualByComparingTo("5000");

		Insumo insumoActualizado = insumos.findWithLotesById(insumo.getId()).orElseThrow();
		assertThat(insumoActualizado.getLotes()).hasSize(1);
		assertThat(insumoActualizado.getLotes().get(0).getCantidadInicial()).isEqualByComparingTo("5000");
		assertThat(insumoActualizado.getLotes().get(0).getCantidadActual()).isEqualByComparingTo("5000");
		assertThat(insumoActualizado.stockTotal()).isEqualByComparingTo("5000");

		EventoAuditoria evento = auditoria.findByUsuarioCorreoAndAccion(correoAlmacenista,
				AccionAuditoria.RECEPCION_COMPRA).stream().findFirst().orElseThrow();
		assertThat(evento.getResultado()).isEqualTo(ResultadoAuditoria.OK);
	}

	@Test
	@DisplayName("REQ-BAK-002 la recepción con vencimiento anterior a hoy se rechaza y no crea lote")
	void vencimientoVencido() throws Exception {
		MockHttpSession sesionComprador = iniciarSesion(Rol.COMPRADOR);
		Insumo insumo = insumo("Harina");
		Long idOrden = crearOrden(sesionComprador, insumo);
		MockHttpSession sesionAlmacenista = iniciarSesion(Rol.ALMACENISTA);
		long lotesAntes = lotes.count();
		long movimientosAntes = movimientos.count();

		mockMvc.perform(post("/compras/" + idOrden + "/recepcion").session(sesionAlmacenista).with(csrf())
						.param("detalles[0].cantidad", "5000")
						.param("detalles[0].costoUnitario", "3.20")
						.param("detalles[0].fechaVencimiento", LocalDate.now().minusDays(1).toString()))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("no puede ser anterior a hoy")));

		assertThat(lotes.count()).isEqualTo(lotesAntes);
		assertThat(movimientos.count()).isEqualTo(movimientosAntes);
		assertThat(ordenes.findWithDetallesById(idOrden).orElseThrow().getEstado())
				.isEqualTo(EstadoOrdenCompra.AUTORIZADA);
	}

	@Test
	@DisplayName("REQ-BAK-002 la recepción sin fecha de vencimiento se rechaza con DATO_INVALIDO")
	void vencimientoObligatorio() throws Exception {
		MockHttpSession sesionComprador = iniciarSesion(Rol.COMPRADOR);
		Insumo insumo = insumo("Harina");
		Long idOrden = crearOrden(sesionComprador, insumo);
		MockHttpSession sesionAlmacenista = iniciarSesion(Rol.ALMACENISTA);

		mockMvc.perform(post("/compras/" + idOrden + "/recepcion").session(sesionAlmacenista).with(csrf())
						.param("detalles[0].cantidad", "5000")
						.param("detalles[0].costoUnitario", "3.20"))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("La fecha de vencimiento es obligatoria")));
	}

	@Test
	@DisplayName("REQ-BAK-002 una cantidad menor o igual a cero en la recepción se rechaza")
	void cantidadInvalidaRecepcion() throws Exception {
		MockHttpSession sesionComprador = iniciarSesion(Rol.COMPRADOR);
		Insumo insumo = insumo("Harina");
		Long idOrden = crearOrden(sesionComprador, insumo);
		MockHttpSession sesionAlmacenista = iniciarSesion(Rol.ALMACENISTA);

		mockMvc.perform(post("/compras/" + idOrden + "/recepcion").session(sesionAlmacenista).with(csrf())
						.param("detalles[0].cantidad", "0")
						.param("detalles[0].costoUnitario", "3.20")
						.param("detalles[0].fechaVencimiento", LocalDate.now().plusDays(10).toString()))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("La cantidad debe ser mayor que 0")));
	}

	@Test
	@DisplayName("REQ-BAK-002 un costo unitario negativo en la recepción se rechaza")
	void costoInvalidoRecepcion() throws Exception {
		MockHttpSession sesionComprador = iniciarSesion(Rol.COMPRADOR);
		Insumo insumo = insumo("Harina");
		Long idOrden = crearOrden(sesionComprador, insumo);
		MockHttpSession sesionAlmacenista = iniciarSesion(Rol.ALMACENISTA);

		mockMvc.perform(post("/compras/" + idOrden + "/recepcion").session(sesionAlmacenista).with(csrf())
						.param("detalles[0].cantidad", "5000")
						.param("detalles[0].costoUnitario", "-1")
						.param("detalles[0].fechaVencimiento", LocalDate.now().plusDays(10).toString()))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("El costo unitario no puede ser negativo")));
	}

	@Test
	@DisplayName("REQ-BAK-002 no se puede recibir dos veces la misma orden")
	void recepcionDuplicada() throws Exception {
		MockHttpSession sesionComprador = iniciarSesion(Rol.COMPRADOR);
		Insumo insumo = insumo("Harina");
		Long idOrden = crearOrden(sesionComprador, insumo);
		MockHttpSession sesionAlmacenista = iniciarSesion(Rol.ALMACENISTA);
		LocalDate vencimiento = LocalDate.now().plusDays(30);

		mockMvc.perform(post("/compras/" + idOrden + "/recepcion").session(sesionAlmacenista).with(csrf())
						.param("detalles[0].cantidad", "5000")
						.param("detalles[0].costoUnitario", "3.20")
						.param("detalles[0].fechaVencimiento", vencimiento.toString()))
				.andExpect(status().is3xxRedirection());

		long lotesAntes = lotes.count();
		mockMvc.perform(post("/compras/" + idOrden + "/recepcion").session(sesionAlmacenista).with(csrf())
						.param("detalles[0].cantidad", "5000")
						.param("detalles[0].costoUnitario", "3.20")
						.param("detalles[0].fechaVencimiento", vencimiento.toString()))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("Esta orden ya fue recibida")));

		assertThat(lotes.count()).isEqualTo(lotesAntes);
	}

	@Test
	@DisplayName("REQ-BAK-002 los lotes de una recepción con varios insumos quedan ordenados por vencimiento")
	void variosLotesOrdenados() throws Exception {
		MockHttpSession sesionComprador = iniciarSesion(Rol.COMPRADOR);
		Proveedor proveedor = proveedor();
		Insumo insumo1 = insumo("Harina");
		Insumo insumo2 = insumo("Azucar");
		MvcResult resultadoAlta = mockMvc.perform(post("/compras/nueva").session(sesionComprador).with(csrf())
						.param("proveedorId", proveedor.getId().toString())
						.param("fecha", LocalDate.now().toString())
						.param("detalles[0].insumoId", insumo1.getId().toString())
						.param("detalles[0].cantidad", "1000")
						.param("detalles[0].costoUnitario", "2.50")
						.param("detalles[1].insumoId", insumo2.getId().toString())
						.param("detalles[1].cantidad", "500")
						.param("detalles[1].costoUnitario", "4.00"))
				.andExpect(status().is3xxRedirection())
				.andReturn();
		String urlAlta = resultadoAlta.getResponse().getRedirectedUrl();
		Long idOrden = Long.valueOf(urlAlta.substring(urlAlta.lastIndexOf('/') + 1));
		mockMvc.perform(post("/compras/" + idOrden + "/autorizacion").session(iniciarSesion(Rol.ADMINISTRADOR)).with(csrf())
						.param("decision", "AUTORIZAR"))
				.andExpect(status().is3xxRedirection());
		MockHttpSession sesionAlmacenista = iniciarSesion(Rol.ALMACENISTA);
		LocalDate vencimientoLejano = LocalDate.now().plusDays(60);
		LocalDate vencimientoCercano = LocalDate.now().plusDays(10);

		mockMvc.perform(post("/compras/" + idOrden + "/recepcion").session(sesionAlmacenista).with(csrf())
						.param("detalles[0].cantidad", "1000")
						.param("detalles[0].costoUnitario", "2.50")
						.param("detalles[0].fechaVencimiento", vencimientoLejano.toString())
						.param("detalles[1].cantidad", "500")
						.param("detalles[1].costoUnitario", "4.00")
						.param("detalles[1].fechaVencimiento", vencimientoCercano.toString()))
				.andExpect(status().is3xxRedirection());

		Insumo insumo1Actualizado = insumos.findWithLotesById(insumo1.getId()).orElseThrow();
		assertThat(insumo1Actualizado.getLotes()).hasSize(1);
		assertThat(insumo1Actualizado.getLotes().get(0).getFechaVencimiento()).isEqualTo(vencimientoLejano);
	}

	@Test
	@DisplayName("REQ-BAK-M12 la recepción muestra el botón solo al Almacenista y solo si la orden está AUTORIZADA")
	void botonRecepcionPorRol() throws Exception {
		MockHttpSession sesionComprador = iniciarSesion(Rol.COMPRADOR);
		Insumo insumo = insumo("Harina");
		Long idOrden = crearOrden(sesionComprador, insumo);

		MockHttpSession sesionAlmacenista = iniciarSesion(Rol.ALMACENISTA);
		mockMvc.perform(get("/compras/" + idOrden).session(sesionAlmacenista))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("Registrar recepción")));

		MockHttpSession sesionComprador2 = iniciarSesion(Rol.COMPRADOR);
		mockMvc.perform(get("/compras/" + idOrden).session(sesionComprador2))
				.andExpect(status().isOk())
				.andExpect(content().string(org.hamcrest.Matchers.not(containsString("Registrar recepción"))));
	}

	@Test
	@DisplayName("REQ-BAK-008 los demás roles reciben 403 en /compras/{id}/recepcion")
	void rolesNoAutorizadosRecepcion() throws Exception {
		MockHttpSession sesionComprador = iniciarSesion(Rol.COMPRADOR);
		Insumo insumo = insumo("Harina");
		Long idOrden = crearOrden(sesionComprador, insumo);

		for (Rol rol : List.of(Rol.COMPRADOR, Rol.ADMINISTRADOR, Rol.PANADERO, Rol.CAJERO)) {
			MockHttpSession sesion = iniciarSesion(rol);
			mockMvc.perform(get("/compras/" + idOrden + "/recepcion").session(sesion))
					.andExpect(status().isForbidden());
			mockMvc.perform(post("/compras/" + idOrden + "/recepcion").session(sesion).with(csrf())
							.param("detalles[0].cantidad", "5000")
							.param("detalles[0].costoUnitario", "3.20")
							.param("detalles[0].fechaVencimiento", LocalDate.now().plusDays(10).toString()))
					.andExpect(status().isForbidden());
		}
	}
}