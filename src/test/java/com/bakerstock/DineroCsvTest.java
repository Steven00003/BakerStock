package com.bakerstock;

import java.math.BigDecimal;
import java.time.LocalDate;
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

import com.bakerstock.dominio.Categoria;
import com.bakerstock.dominio.Insumo;
import com.bakerstock.dominio.Proveedor;
import com.bakerstock.dominio.Rol;
import com.bakerstock.dominio.UnidadBase;
import com.bakerstock.dominio.Usuario;
import com.bakerstock.repositorio.InsumoRepository;
import com.bakerstock.repositorio.OrdenCompraRepository;
import com.bakerstock.repositorio.ProveedorRepository;
import com.bakerstock.repositorio.UsuarioRepository;
import com.bakerstock.web.Dinero;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class DineroCsvTest {

	private static final String CLAVE = "ClaveSegura1*";

	@Autowired
	private MockMvc mockMvc;
	@Autowired
	private Dinero dinero;
	@Autowired
	private UsuarioRepository usuarios;
	@Autowired
	private ProveedorRepository proveedores;
	@Autowired
	private InsumoRepository insumos;
	@Autowired
	private OrdenCompraRepository ordenes;
	@Autowired
	private PasswordEncoder encoder;

	private MockHttpSession iniciarSesion(Rol rol) throws Exception {
		Usuario usuario = new Usuario();
		usuario.setNombre(rol.name());
		usuario.setCorreo(rol.name().toLowerCase() + "-" + UUID.randomUUID() + "@bakerstock.test");
		usuario.setContrasenaHash(encoder.encode(CLAVE));
		usuario.setRol(rol);
		usuario.setActivo(true);
		usuario = usuarios.save(usuario);
		MvcResult login = mockMvc.perform(formLogin().user(usuario.getCorreo()).password(CLAVE))
				.andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl("/"))
				.andReturn();
		return (MockHttpSession) login.getRequest().getSession(false);
	}

	@Test
	@DisplayName("REQ-BAK-M11 Dinero.numeroPlano conserva enteros y decimales sin formato monetario")
	void numeroPlano() {
		assertThat(dinero.numeroPlano(new BigDecimal("2000"))).isEqualTo("2000");
		assertThat(dinero.numeroPlano(new BigDecimal("3.20"))).isEqualTo("3.20");
		assertThat(dinero.numeroPlano(new BigDecimal("1250000.99"))).isEqualTo("1250000.99");
	}

	@Test
	@DisplayName("REQ-BAK-M11 el CSV de órdenes usa números planos con un costo de 3,20")
	void csvOrdenesConCostoDecimal() throws Exception {
		Insumo insumo = new Insumo();
		insumo.setNombre("Harina CSV-" + UUID.randomUUID());
		insumo.setUnidadBase(UnidadBase.G);
		insumo.setCategoria(Categoria.HARINAS);
		insumo.setStockMinimo(new BigDecimal("1000"));
		insumo.setActivo(true);
		insumo = insumos.save(insumo);

		Proveedor proveedor = new Proveedor();
		proveedor.setNombre("Proveedor CSV-" + UUID.randomUUID());
		proveedor.setNit("90" + UUID.randomUUID().toString().substring(0, 6) + "-C");
		proveedor.setTelefono("3000000000");
		proveedor.setActivo(true);
		proveedor = proveedores.save(proveedor);

		MvcResult alta = mockMvc.perform(post("/compras/nueva").session(iniciarSesion(Rol.COMPRADOR)).with(csrf())
						.param("proveedorId", proveedor.getId().toString())
						.param("fecha", LocalDate.now().toString())
						.param("detalles[0].insumoId", insumo.getId().toString())
						.param("detalles[0].cantidad", "1000")
						.param("detalles[0].costoUnitario", "3.20"))
				.andExpect(status().is3xxRedirection())
				.andReturn();
		String url = alta.getResponse().getRedirectedUrl();
		Long id = Long.valueOf(url.substring(url.lastIndexOf('/') + 1));
		mockMvc.perform(post("/compras/" + id + "/autorizacion").session(iniciarSesion(Rol.ADMINISTRADOR)).with(csrf())
						.param("decision", "AUTORIZAR"))
				.andExpect(status().is3xxRedirection());
		assertThat(ordenes.findById(id).orElseThrow().getMontoTotal().scale()).isZero();

		String csv = mockMvc.perform(get("/compras.csv").session(iniciarSesion(Rol.ADMINISTRADOR)))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
		assertThat(csv).contains("3.20").doesNotContain("$", "3,20", "1.000");
	}
}
