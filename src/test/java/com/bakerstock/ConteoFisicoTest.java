package com.bakerstock;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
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

import com.bakerstock.dominio.ConteoFisico;
import com.bakerstock.dominio.Insumo;
import com.bakerstock.dominio.Lote;
import com.bakerstock.dominio.MovimientoInventario;
import com.bakerstock.dominio.Rol;
import com.bakerstock.dominio.TipoMovimiento;
import com.bakerstock.dominio.UnidadBase;
import com.bakerstock.dominio.Usuario;
import com.bakerstock.dominio.Categoria;
import com.bakerstock.repositorio.ConteoFisicoRepository;
import com.bakerstock.repositorio.InsumoRepository;
import com.bakerstock.repositorio.LoteRepository;
import com.bakerstock.repositorio.MovimientoInventarioRepository;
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
class ConteoFisicoTest {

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
	private MovimientoInventarioRepository movimientos;

	@Autowired
	private ConteoFisicoRepository conteos;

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

	private Lote lote(Insumo insumo, String cantidad, LocalDate vencimiento) {
		Lote lote = new Lote();
		lote.setInsumo(insumo);
		lote.setNumeroLote("L-" + UUID.randomUUID());
		lote.setCantidadInicial(new BigDecimal(cantidad));
		lote.setCantidadActual(new BigDecimal(cantidad));
		lote.setCostoUnitario(new BigDecimal("2.00"));
		lote.setFechaRecepcion(LocalDate.now());
		lote.setFechaVencimiento(vencimiento);
		return lotes.save(lote);
	}

	@Test
	@DisplayName("REQ-BAK-012 conteo exacto registra el conteo sin movimiento de ajuste")
	void conteoExacto() throws Exception {
		Insumo insumo = insumo("Harina");
		lote(insumo, "1000", LocalDate.now().plusDays(10));
		MockHttpSession sesion = iniciarSesion(Rol.ALMACENISTA);
		long movimientosAntes = movimientos.count();
		long conteosAntes = conteos.count();

		mockMvc.perform(post("/inventario/conteos/nuevo").session(sesion).with(csrf())
						.param("insumoId", insumo.getId().toString())
						.param("cantidadContada", "1000")
						.param("causa", ""))
				.andExpect(status().is3xxRedirection())
				.andExpect(redirectedUrlPattern("/inventario/conteos*"));

		assertThat(conteos.count()).isEqualTo(conteosAntes + 1);
		assertThat(movimientos.count()).isEqualTo(movimientosAntes);
		ConteoFisico conteo = conteos.findAll().get(conteos.findAll().size() - 1);
		assertThat(conteo.getCantidadSistema()).isEqualByComparingTo("1000");
		assertThat(conteo.getCantidadContada()).isEqualByComparingTo("1000");
		assertThat(conteo.getDiferencia()).isEqualByComparingTo("0");
	}

	@Test
	@DisplayName("REQ-BAK-012 faltante genera ajuste por FEFO y descuenta stock")
	void faltante() throws Exception {
		Insumo insumo = insumo("Harina");
		lote(insumo, "600", LocalDate.now().plusDays(5));
		lote(insumo, "500", LocalDate.now().plusDays(10));
		MockHttpSession sesion = iniciarSesion(Rol.ALMACENISTA);
		long movimientosAntes = movimientos.count();

		mockMvc.perform(post("/inventario/conteos/nuevo").session(sesion).with(csrf())
						.param("insumoId", insumo.getId().toString())
						.param("cantidadContada", "950")
						.param("causa", "MERMA"))
				.andExpect(status().is3xxRedirection());

		assertThat(movimientos.count()).isEqualTo(movimientosAntes + 1);
		Insumo insumoActualizado = insumos.findWithLotesById(insumo.getId()).orElseThrow();
		assertThat(insumoActualizado.stockTotal()).isEqualByComparingTo("950");
		MovimientoInventario ultimo = movimientos.findAll().get(movimientos.findAll().size() - 1);
		assertThat(ultimo.getTipo()).isEqualTo(TipoMovimiento.AJUSTE);
		assertThat(ultimo.getMotivo()).isEqualTo("CONTEO");
		assertThat(ultimo.getSaldoResultante()).isEqualByComparingTo("950");
	}

	@Test
	@DisplayName("REQ-BAK-012 sobrante se suma al lote vigente con vencimiento más lejano")
	void sobrante() throws Exception {
		Insumo insumo = insumo("Harina");
		Lote loteCercano = lote(insumo, "600", LocalDate.now().plusDays(5));
		Lote loteLejano = lote(insumo, "500", LocalDate.now().plusDays(10));
		MockHttpSession sesion = iniciarSesion(Rol.ALMACENISTA);

		mockMvc.perform(post("/inventario/conteos/nuevo").session(sesion).with(csrf())
						.param("insumoId", insumo.getId().toString())
						.param("cantidadContada", "1200")
						.param("causa", "ERROR_DE_CONTEO"))
				.andExpect(status().is3xxRedirection());

		Lote loteCercanoActualizado = lotes.findById(loteCercano.getId()).orElseThrow();
		Lote loteLejanoActualizado = lotes.findById(loteLejano.getId()).orElseThrow();
		assertThat(loteCercanoActualizado.getCantidadActual()).isEqualByComparingTo("600");
		assertThat(loteLejanoActualizado.getCantidadActual()).isEqualByComparingTo("600");
		Insumo insumoActualizado = insumos.findWithLotesById(insumo.getId()).orElseThrow();
		assertThat(insumoActualizado.stockTotal()).isEqualByComparingTo("1200");
	}

	@Test
	@DisplayName("REQ-BAK-012 sobrante sin lote vigente se rechaza con mensaje claro")
	void sobranteSinLoteVigente() throws Exception {
		Insumo insumo = insumo("Harina");
		lote(insumo, "500", LocalDate.now().minusDays(1));
		MockHttpSession sesion = iniciarSesion(Rol.ALMACENISTA);

		mockMvc.perform(post("/inventario/conteos/nuevo").session(sesion).with(csrf())
						.param("insumoId", insumo.getId().toString())
						.param("cantidadContada", "10")
						.param("causa", "OTRA"))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("No hay un lote vigente para aplicar el sobrante")));
	}

	@Test
	@DisplayName("REQ-BAK-012 faltante sin causa se rechaza con DATO_INVALIDO")
	void faltanteSinCausa() throws Exception {
		Insumo insumo = insumo("Harina");
		lote(insumo, "1000", LocalDate.now().plusDays(10));
		MockHttpSession sesion = iniciarSesion(Rol.ALMACENISTA);

		mockMvc.perform(post("/inventario/conteos/nuevo").session(sesion).with(csrf())
						.param("insumoId", insumo.getId().toString())
						.param("cantidadContada", "950")
						.param("causa", ""))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("Hay una diferencia de")));
	}

	@Test
	@DisplayName("REQ-BAK-012 cantidad contada negativa se rechaza con DATO_INVALIDO")
	void cantidadNegativa() throws Exception {
		Insumo insumo = insumo("Harina");
		lote(insumo, "1000", LocalDate.now().plusDays(10));
		MockHttpSession sesion = iniciarSesion(Rol.ALMACENISTA);

		mockMvc.perform(post("/inventario/conteos/nuevo").session(sesion).with(csrf())
						.param("insumoId", insumo.getId().toString())
						.param("cantidadContada", "-1")
						.param("causa", "MERMA"))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("La cantidad contada no puede ser negativa")));
	}

	@Test
	@DisplayName("REQ-BAK-012 el Administrador consulta el listado, pero no registra")
	void administradorConsultaPeroNoRegistra() throws Exception {
		MockHttpSession sesionAlmacenista = iniciarSesion(Rol.ALMACENISTA);
		Insumo insumo = insumo("Harina");
		lote(insumo, "1000", LocalDate.now().plusDays(10));
		mockMvc.perform(post("/inventario/conteos/nuevo").session(sesionAlmacenista).with(csrf())
						.param("insumoId", insumo.getId().toString())
						.param("cantidadContada", "1000")
						.param("causa", ""))
				.andExpect(status().is3xxRedirection());

		MockHttpSession sesionAdmin = iniciarSesion(Rol.ADMINISTRADOR);
		mockMvc.perform(get("/inventario/conteos").session(sesionAdmin))
				.andExpect(status().isOk());

		mockMvc.perform(get("/inventario/conteos/nuevo").session(sesionAdmin))
				.andExpect(status().isForbidden());
		mockMvc.perform(post("/inventario/conteos/nuevo").session(sesionAdmin).with(csrf())
						.param("insumoId", insumo.getId().toString())
						.param("cantidadContada", "900")
						.param("causa", "MERMA"))
				.andExpect(status().isForbidden());
	}

	@Test
	@DisplayName("REQ-BAK-012 los demás roles reciben 403")
	void rolesNoAutorizados() throws Exception {
		for (Rol rol : List.of(Rol.COMPRADOR, Rol.PANADERO, Rol.CAJERO)) {
			MockHttpSession sesion = iniciarSesion(rol);
			mockMvc.perform(get("/inventario/conteos").session(sesion))
					.andExpect(status().isForbidden());
			mockMvc.perform(get("/inventario/conteos/nuevo").session(sesion))
					.andExpect(status().isForbidden());
		}
	}

	@Test
	@DisplayName("REQ-BAK-012 tras un ajuste, el saldo del último movimiento del kardex coincide con el stock actual")
	void saldoKardex() throws Exception {
		Insumo insumo = insumo("Harina");
		lote(insumo, "1000", LocalDate.now().plusDays(10));
		MockHttpSession sesion = iniciarSesion(Rol.ALMACENISTA);
		mockMvc.perform(post("/inventario/conteos/nuevo").session(sesion).with(csrf())
						.param("insumoId", insumo.getId().toString())
						.param("cantidadContada", "950")
						.param("causa", "MERMA"))
				.andExpect(status().is3xxRedirection());

		Insumo insumoActualizado = insumos.findWithLotesById(insumo.getId()).orElseThrow();
		assertThat(insumoActualizado.stockTotal()).isEqualByComparingTo("950");

		MovimientoInventario ultimo = movimientos.findAll().stream()
				.filter(m -> m.getInsumo().getId().equals(insumo.getId()))
				.reduce((a, b) -> b).orElseThrow();
		assertThat(ultimo.getSaldoResultante()).isEqualByComparingTo("950");
	}
}