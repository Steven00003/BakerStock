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
import com.bakerstock.dominio.EventoAuditoria;
import com.bakerstock.dominio.Proveedor;
import com.bakerstock.dominio.ResultadoAuditoria;
import com.bakerstock.dominio.Rol;
import com.bakerstock.dominio.Usuario;
import com.bakerstock.repositorio.EventoAuditoriaRepository;
import com.bakerstock.repositorio.ProveedorRepository;
import com.bakerstock.repositorio.UsuarioRepository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * REQ-DESC-022: edición de proveedores con validación de NIT duplicado.
 * Editan Comprador y Administrador; Almacenista, Panadero y Cajero: 403.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ProveedorEdicionTest {

	private static final String CLAVE = "ClaveSegura1*";

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private UsuarioRepository usuarios;

	@Autowired
	private ProveedorRepository proveedores;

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

	private Proveedor crearProveedor(String nombre, String nit, String telefono, String correo) {
		Proveedor proveedor = new Proveedor();
		proveedor.setNombre(nombre);
		proveedor.setNit(nit);
		proveedor.setTelefono(telefono);
		proveedor.setCorreo(correo);
		proveedor.setActivo(true);
		return proveedores.save(proveedor);
	}

	@Test
	@DisplayName("REQ-DESC-022.1 el Comprador edita el teléfono y la dirección de un proveedor: se guardan y queda auditado PROVEEDOR_EDITADO")
	void compradorEditaProveedor() throws Exception {
		String nit = "90" + UUID.randomUUID().toString().substring(0, 6) + "-1";
		Proveedor proveedor = crearProveedor("Lácteos del Norte S.A.S.", nit, "3001110000", "ventas@norte.test");
		String correoComprador = crearUsuario(Rol.COMPRADOR);
		MockHttpSession sesion = iniciarSesion(correoComprador);

		String cuerpo = mockMvc.perform(get("/proveedores/{id}/editar", proveedor.getId()).session(sesion))
				.andExpect(status().isOk())
				.andReturn()
				.getResponse()
				.getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
		/* Thymeleaf escapa los acentos como entidades HTML. */
		assertThat(cuerpo).contains("cteos del Norte S.A.S.");

		mockMvc.perform(post("/proveedores/{id}/editar", proveedor.getId()).session(sesion).with(csrf())
						.param("nombre", "Lácteos del Norte S.A.S.")
						.param("nit", nit)
						.param("telefono", "3129990000")
						.param("correo", "nuevo@norte.test")
						.param("direccion", "Carrera 7 # 71-21, Bogotá"))
				.andExpect(status().is3xxRedirection())
				.andExpect(redirectedUrl("/proveedores"));

		Proveedor guardado = proveedores.findById(proveedor.getId()).orElseThrow();
		assertThat(guardado.getTelefono()).isEqualTo("3129990000");
		assertThat(guardado.getCorreo()).isEqualTo("nuevo@norte.test");
		assertThat(guardado.getDireccion()).isEqualTo("Carrera 7 # 71-21, Bogotá");

		EventoAuditoria evento = auditoria
				.findByUsuarioCorreoAndAccion(correoComprador, AccionAuditoria.PROVEEDOR_EDITADO)
				.stream().findFirst().orElseThrow();
		assertThat(evento.getResultado()).isEqualTo(ResultadoAuditoria.OK);
	}

	@Test
	@DisplayName("REQ-DESC-022.2 el Administrador edita proveedores; Almacenista, Panadero y Cajero reciben 403")
	void administradorEditaYDemas403() throws Exception {
		String nit = "90" + UUID.randomUUID().toString().substring(0, 6) + "-2";
		Proveedor proveedor = crearProveedor("Empaques Doble Fondo Ltda.", nit, "3002220000", "");

		MockHttpSession admin = iniciarSesion(crearUsuario(Rol.ADMINISTRADOR));
		mockMvc.perform(post("/proveedores/{id}/editar", proveedor.getId()).session(admin).with(csrf())
						.param("nombre", "Empaques Doble Fondo Ltda.")
						.param("nit", nit)
						.param("telefono", "3003330000")
						.param("correo", "")
						.param("direccion", "Calle 10 # 5-9, Medellín"))
				.andExpect(status().is3xxRedirection())
				.andExpect(redirectedUrl("/proveedores"));
		assertThat(proveedores.findById(proveedor.getId()).orElseThrow().getTelefono())
				.isEqualTo("3003330000");

		for (Rol rol : new Rol[] { Rol.ALMACENISTA, Rol.PANADERO, Rol.CAJERO }) {
			MockHttpSession sesion = iniciarSesion(crearUsuario(rol));
			mockMvc.perform(get("/proveedores/{id}/editar", proveedor.getId()).session(sesion))
					.andExpect(status().isForbidden())
					.andExpect(content().string(containsString("Acceso denegado")));
			mockMvc.perform(post("/proveedores/{id}/editar", proveedor.getId()).session(sesion).with(csrf())
							.param("nombre", "Cambio indebido")
							.param("nit", nit)
							.param("telefono", "3000000000")
							.param("correo", "")
							.param("direccion", ""))
					.andExpect(status().isForbidden());
		}
		assertThat(proveedores.findById(proveedor.getId()).orElseThrow().getNombre())
				.isEqualTo("Empaques Doble Fondo Ltda.");
	}

	@Test
	@DisplayName("REQ-DESC-022.3 editar con el NIT de otro proveedor: rechaza con DATO_DUPLICADO y no cambia el NIT")
	void nitDuplicadoAlEditar() throws Exception {
		String nitOtro = "90" + UUID.randomUUID().toString().substring(0, 6) + "-3";
		crearProveedor("Distribuidora Confitera S.A.S.", nitOtro, "3004440000", "confitera@test");
		String nitPropio = "90" + UUID.randomUUID().toString().substring(0, 6) + "-4";
		Proveedor proveedor = crearProveedor("Grasas del Campo S.A.S.", nitPropio, "3005550000", "");
		MockHttpSession sesion = iniciarSesion(Rol.COMPRADOR);
		long antes = proveedores.count();

		mockMvc.perform(post("/proveedores/{id}/editar", proveedor.getId()).session(sesion).with(csrf())
						.param("nombre", "Grasas del Campo S.A.S.")
						.param("nit", nitOtro)
						.param("telefono", "3005550000")
						.param("correo", "")
						.param("direccion", ""))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("Ya existe un proveedor con el NIT")));

		assertThat(proveedores.count()).isEqualTo(antes);
		assertThat(proveedores.findById(proveedor.getId()).orElseThrow().getNit()).isEqualTo(nitPropio);
	}

	@Test
	@DisplayName("REQ-DESC-022.4 editar conservando el NIT del mismo proveedor y cambiando el resto: se acepta")
	void nitPropioConservado() throws Exception {
		String nit = "90" + UUID.randomUUID().toString().substring(0, 6) + "-5";
		Proveedor proveedor = crearProveedor("Café y Anexos del Huila S.A.S.", nit, "3006660000", "");
		MockHttpSession sesion = iniciarSesion(Rol.COMPRADOR);

		mockMvc.perform(post("/proveedores/{id}/editar", proveedor.getId()).session(sesion).with(csrf())
						.param("nombre", "Café y Anexos del Huila S.A.S.")
						.param("nit", nit)
						.param("telefono", "3007770000")
						.param("correo", "cafe@huila.test")
						.param("direccion", "Avenida 1 # 2-3, Neiva"))
				.andExpect(status().is3xxRedirection())
				.andExpect(redirectedUrl("/proveedores"));

		assertThat(proveedores.findById(proveedor.getId()).orElseThrow().getCorreo())
				.isEqualTo("cafe@huila.test");
	}

	@Test
	@DisplayName("REQ-DESC-022.5 editar sin teléfono ni correo: rechaza con DATO_INVALIDO (falta el dato de contacto)")
	void sinDatoDeContactoAlEditar() throws Exception {
		String nit = "90" + UUID.randomUUID().toString().substring(0, 6) + "-6";
		Proveedor proveedor = crearProveedor("Frutas del Valle S.A.S.", nit, "3008880000", "");
		MockHttpSession sesion = iniciarSesion(Rol.COMPRADOR);

		mockMvc.perform(post("/proveedores/{id}/editar", proveedor.getId()).session(sesion).with(csrf())
						.param("nombre", "Frutas del Valle S.A.S.")
						.param("nit", nit)
						.param("telefono", "")
						.param("correo", "")
						.param("direccion", ""))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("Agrega un teléfono o un correo de contacto")));

		assertThat(proveedores.findById(proveedor.getId()).orElseThrow().getTelefono())
				.isEqualTo("3008880000");
	}

	@Test
	@DisplayName("REQ-DESC-022.6 el Comprador y el Administrador ven el botón Editar en cada proveedor; los demás roles no acceden")
	void botonesEditarEnLaLista() throws Exception {
		String nit = "90" + UUID.randomUUID().toString().substring(0, 6) + "-7";
		crearProveedor("Cliente de prueba para botones S.A.S.", nit, "3009990000", "");

		MockHttpSession comprador = iniciarSesion(crearUsuario(Rol.COMPRADOR));
		mockMvc.perform(get("/proveedores").session(comprador))
				.andExpect(status().isOk())
				.andExpect(content().string(allOf(
						containsString("Editar"),
						containsString("Registrar proveedor"))));

		MockHttpSession almacenista = iniciarSesion(crearUsuario(Rol.ALMACENISTA));
		mockMvc.perform(get("/proveedores").session(almacenista))
				.andExpect(status().isForbidden());

		MockHttpSession panadero = iniciarSesion(crearUsuario(Rol.PANADERO));
		mockMvc.perform(get("/proveedores").session(panadero))
				.andExpect(status().isForbidden());

		MockHttpSession cajero = iniciarSesion(crearUsuario(Rol.CAJERO));
		mockMvc.perform(get("/proveedores").session(cajero))
				.andExpect(status().isForbidden());
	}

}
