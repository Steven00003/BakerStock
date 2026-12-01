package com.bakerstock.config;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import com.bakerstock.dominio.Categoria;
import com.bakerstock.dominio.Insumo;
import com.bakerstock.dominio.Lote;
import com.bakerstock.dominio.MovimientoInventario;
import com.bakerstock.dominio.Producto;
import com.bakerstock.dominio.Receta;
import com.bakerstock.dominio.RecetaInsumo;
import com.bakerstock.dominio.Proveedor;
import com.bakerstock.dominio.TipoMovimiento;
import com.bakerstock.dominio.EstadoVenta;
import com.bakerstock.dominio.Rol;
import com.bakerstock.dominio.UnidadBase;
import com.bakerstock.dominio.Venta;
import com.bakerstock.dominio.VentaLinea;
import com.bakerstock.dominio.Usuario;
import com.bakerstock.repositorio.InsumoRepository;
import com.bakerstock.repositorio.LoteRepository;
import com.bakerstock.repositorio.MovimientoInventarioRepository;
import com.bakerstock.repositorio.ProductoRepository;
import com.bakerstock.repositorio.ProveedorRepository;
import com.bakerstock.repositorio.RecetaRepository;
import com.bakerstock.repositorio.UsuarioRepository;
import com.bakerstock.repositorio.VentaRepository;

@Component
@Profile({"dev", "cloud"})
public class DataSeeder implements ApplicationRunner {

	private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);
	private static final String DOMINIO = "@bakerstock.test";

	private final Clock clock;
	private final UsuarioRepository usuarioRepository;
	private final InsumoRepository insumoRepository;
	private final LoteRepository loteRepository;
	private final MovimientoInventarioRepository movimientoRepository;
	private final ProveedorRepository proveedorRepository;
	private final RecetaRepository recetaRepository;
	private final ProductoRepository productoRepository;
	private final VentaRepository ventaRepository;
	private final PasswordEncoder passwordEncoder;
	private final boolean cargaDemo;
	private final boolean cargaVolumen;

	public DataSeeder(Clock clock, UsuarioRepository usuarioRepository, InsumoRepository insumoRepository,
			LoteRepository loteRepository, MovimientoInventarioRepository movimientoRepository,
			ProveedorRepository proveedorRepository, RecetaRepository recetaRepository,
			ProductoRepository productoRepository, VentaRepository ventaRepository,
			PasswordEncoder passwordEncoder,
			@Value("${bakerstock.carga-demo:false}") boolean cargaDemo,
			@Value("${bakerstock.carga-volumen:false}") boolean cargaVolumen) {
		this.clock = clock;
		this.usuarioRepository = usuarioRepository;
		this.insumoRepository = insumoRepository;
		this.loteRepository = loteRepository;
		this.movimientoRepository = movimientoRepository;
		this.proveedorRepository = proveedorRepository;
		this.recetaRepository = recetaRepository;
		this.productoRepository = productoRepository;
		this.ventaRepository = ventaRepository;
		this.passwordEncoder = passwordEncoder;
		this.cargaDemo = cargaDemo;
		this.cargaVolumen = cargaVolumen;
	}

	@Override
	public void run(ApplicationArguments args) {
		seedUsuarios();
		seedInsumos();
		seedProveedores();
		seedReceta();
		seedCargaVolumen();
		seedDemoVentas();
	}

	private void seedProveedores() {
		if (proveedorRepository.count() > 0) {
			return;
		}
		for (String[] datos : new String[][] {
				{"Distribuidora de Harinas del Valle S.A.S.", "900123456-1", "3001234567", "ventas@harinasdelvalle.test", "Calle 45 # 23-16, Bogota"},
				{"Humedos y Lacteos Andinos S.A.S.", "900234567-2", "3102345678", "pedidos@andinoslacteos.test", "Avenida 68 # 40-10, Bogota"},
				{"Empaques de Papel Sol Ltda.", "900345678-3", "3203456789", "contacto@empaquessol.test", "Carrera 30 # 5-51, Medellin"}}) {
			Proveedor proveedor = new Proveedor();
			proveedor.setNombre(datos[0]);
			proveedor.setNit(datos[1]);
			proveedor.setTelefono(datos[2]);
			proveedor.setCorreo(datos[3]);
			proveedor.setDireccion(datos[4]);
			proveedor.setActivo(true);
			proveedorRepository.save(proveedor);
		}
	}

	private void seedUsuarios() {
		if (usuarioRepository.count() > 0) {
			return;
		}
		String contrasena = System.getenv("BAKERSTOCK_SEED_PASSWORD");
		if (contrasena == null || contrasena.isBlank()) {
			contrasena = aleatoria();
			log.info("BAKERSTOCK_SEED_PASSWORD no definida; contraseña sembrada (se imprime una sola vez): {}",
					contrasena);
		}
		for (Rol rol : Rol.values()) {
			crear(rol, contrasena);
		}
	}

	private void seedInsumos() {
		if (insumoRepository.count() > 0) {
			return;
		}
		LocalDate hoy = LocalDate.now(clock);
		Insumo harina = insumo("Harina de trigo", UnidadBase.G, Categoria.HARINAS, "5000");
		Insumo harinaIntegral = insumo("Harina integral", UnidadBase.G, Categoria.HARINAS, "3000");
		Insumo azucar = insumo("Azúcar refinada", UnidadBase.G, Categoria.AZUCARES, "4000");
		Insumo levadura = insumo("Levadura seca", UnidadBase.G, Categoria.LEVADURAS_Y_AGENTES, "500");
		Insumo mantequilla = insumo("Mantequilla", UnidadBase.G, Categoria.GRASAS, "2000");
		Insumo leche = insumo("Leche entera", UnidadBase.ML, Categoria.LACTEOS_Y_HUEVOS, "6000");
		Insumo huevo = insumo("Huevo fresco", UnidadBase.UNIDAD, Categoria.LACTEOS_Y_HUEVOS, "120");
		Insumo bolsa = insumo("Bolsa de papel", UnidadBase.UNIDAD, Categoria.EMPAQUES, "200");
		List.of(harina, harinaIntegral, azucar, levadura, mantequilla, leche, huevo, bolsa)
				.forEach(insumoRepository::save);

		lote(harina, "HAR-001", "20000", hoy.minusDays(60), hoy.minusDays(10));
		lote(harina, "HAR-002", "25000", hoy.minusDays(5), hoy.plusDays(90));
		lote(levadura, "LEV-001", "1500", hoy.minusDays(10), hoy.plusDays(3));
		lote(azucar, "AZU-001", "30000", hoy.minusDays(20), hoy.plusDays(200));
		lote(mantequilla, "MAN-001", "8000", hoy.minusDays(15), hoy.plusDays(45));
		lote(huevo, "HUE-001", "150", hoy.minusDays(2), hoy.plusDays(12));

		registrarSaldosIniciales(List.of(harina, harinaIntegral, azucar, levadura, mantequilla, leche, huevo, bolsa));
	}

	private Insumo obtenerInsumoBase(String nombre, UnidadBase unidadBase, Categoria categoria, String stockMinimo) {
		return insumoRepository.findByNombreIgnoreCase(nombre)
				.or(() -> insumoRepository.findAll().stream()
						.filter(i -> i.getNombre() != null && i.getNombre().toLowerCase().startsWith(nombre.toLowerCase()))
						.findFirst())
				.orElse(null);
	}

	private void seedReceta() {
		if (recetaRepository.count() > 0) {
			return;
		}
		Insumo harina = obtenerInsumoBase("Harina de trigo", UnidadBase.G, Categoria.HARINAS, "5000");
		Insumo levadura = obtenerInsumoBase("Levadura seca", UnidadBase.G, Categoria.LEVADURAS_Y_AGENTES, "500");
		Insumo azucar = obtenerInsumoBase("Azúcar refinada", UnidadBase.G, Categoria.AZUCARES, "4000");
		Insumo mantequilla = obtenerInsumoBase("Mantequilla", UnidadBase.G, Categoria.GRASAS, "2000");
		if (harina == null || levadura == null || azucar == null || mantequilla == null) {
			return;
		}

		Receta receta = new Receta();
		receta.setNombre("Pan francés");
		receta.setRendimiento(new BigDecimal("20"));
		receta.setUnidadRendimiento("unidades");

		agregarInsumo(receta, harina, "2000");
		agregarInsumo(receta, levadura, "40");
		agregarInsumo(receta, azucar, "1000");
		agregarInsumo(receta, mantequilla, "500");

		Producto producto = new Producto();
		producto.setNombre("Pan francés");
		producto.setPrecioVenta(new BigDecimal("2000"));
		producto.setStock(new BigDecimal("20"));
		producto.setReceta(receta);
		receta.setProducto(producto);

		recetaRepository.save(receta);
	}

	private void agregarInsumo(Receta receta, Insumo insumo, String cantidad) {
		RecetaInsumo ri = new RecetaInsumo();
		ri.setReceta(receta);
		ri.setInsumo(insumo);
		ri.setCantidad(new BigDecimal(cantidad));
		receta.getInsumos().add(ri);
	}

	/**
	 * Carga opcional para medir NFR-BAK-001 (AC-N001.1): completa la base de
	 * datos hasta 50 insumos y 200 lotes. Se activa con la propiedad
	 * bakerstock.carga-volumen=true (por ejemplo al arrancar:
	 * --bakerstock.carga-volumen=true).
	 */
	private void seedCargaVolumen() {
		if (!cargaVolumen) {
			return;
		}
		LocalDate hoy = LocalDate.now(clock);
		long faltanInsumos = 50 - insumoRepository.count();
		List<Insumo> demo = new ArrayList<>();
		for (int i = 1; i <= faltanInsumos; i++) {
			Categoria[] categorias = Categoria.values();
			Insumo insumo = new Insumo();
			insumo.setNombre("Insumo de demostración " + i);
			insumo.setUnidadBase(i % 3 == 0 ? UnidadBase.UNIDAD : (i % 3 == 2 ? UnidadBase.ML : UnidadBase.G));
			insumo.setCategoria(categorias[i % categorias.length]);
			insumo.setStockMinimo(new BigDecimal("1000"));
			insumo.setActivo(true);
			demo.add(insumo);
		}
		insumoRepository.saveAll(demo);

		long faltanLotes = 200 - loteRepository.count();
		List<Lote> porGuardar = new ArrayList<>();
		for (int n = 1; n <= faltanLotes; n++) {
			Insumo insumo = demo.get((int) ((n - 1) % demo.size()));
			Lote lote = new Lote();
			lote.setInsumo(insumo);
			lote.setNumeroLote("DEMO-" + n);
			BigDecimal cantidad = new BigDecimal(100 + (n % 20) * 250);
			lote.setCantidadInicial(cantidad);
			lote.setCantidadActual(cantidad);
			lote.setCostoUnitario(new BigDecimal("1.500"));
			lote.setFechaRecepcion(hoy.minusDays(10 + n % 100));
			lote.setFechaVencimiento(n % 10 == 0 ? hoy.minusDays(n % 30 + 1) : hoy.plusDays((n % 350) + 1));
			porGuardar.add(lote);
		}
		loteRepository.saveAll(porGuardar);
		registrarSaldosIniciales(demo);
		log.info("Carga de demostración aplicada: {} insumos y {} lotes en total",
				insumoRepository.count(), loteRepository.count());
	}

	private void seedDemoVentas() {
		if (!cargaDemo || ventaRepository.count() > 0) {
			return;
		}
		Producto producto = productoRepository.findAll().stream()
				.filter(p -> "Pan francés".equals(p.getNombre()))
				.findFirst()
				.orElse(null);
		List<Usuario> cajeros = usuarioRepository.findAll().stream()
				.filter(u -> u.getRol() == Rol.CAJERO && u.isActivo())
				.toList();
		if (producto == null || cajeros.isEmpty()) {
			return;
		}

		LocalDate hoy = LocalDate.now(clock);
		LocalDate inicio = hoy.minusDays(13);
		java.util.Random random = new java.util.Random(42);
		List<Venta> ventas = new ArrayList<>();
		BigDecimal unidadesRegistradas = BigDecimal.ZERO;
		int descuentosDirectos = 0;
		boolean pendienteCreada = false;
		boolean rechazadaCreada = false;

		for (int dia = 0; dia < 14; dia++) {
			LocalDate fecha = inicio.plusDays(dia);
			int cantidadVentas = 1 + random.nextInt(4);
			for (int v = 0; v < cantidadVentas; v++) {
				Venta venta = new Venta();
				venta.setFecha(fecha);
				venta.setCajero(cajeros.get(random.nextInt(cajeros.size())));
				venta.setEstado(EstadoVenta.REGISTRADA);

				int cantidad = 1 + random.nextInt(3);
				BigDecimal subtotal = producto.getPrecioVenta().multiply(new BigDecimal(cantidad));
				BigDecimal descuento = BigDecimal.ZERO;

				if (!pendienteCreada && dia == 13 && v == 0) {
					venta.setEstado(EstadoVenta.PENDIENTE_AUTORIZACION);
					descuento = new BigDecimal("15");
					pendienteCreada = true;
				} else if (!rechazadaCreada && dia == 12 && v == 0) {
					venta.setEstado(EstadoVenta.RECHAZADA);
					venta.setMotivoRechazo("Cliente desisti?");
					descuento = BigDecimal.ZERO;
					rechazadaCreada = true;
				} else if (descuentosDirectos < 2) {
					descuento = descuentosDirectos == 0 ? new BigDecimal("5") : new BigDecimal("10");
					descuentosDirectos++;
				}

				venta.setDescuentoPorcentaje(descuento);
				BigDecimal factor = BigDecimal.ONE.subtract(descuento.divide(new BigDecimal("100"), 6, java.math.RoundingMode.HALF_UP));
				BigDecimal total = subtotal.multiply(factor).setScale(0, java.math.RoundingMode.HALF_UP);
				venta.setTotal(total);

				VentaLinea linea = new VentaLinea();
				linea.setVenta(venta);
				linea.setProducto(producto);
				linea.setCantidad(new BigDecimal(cantidad));
				linea.setPrecioUnitario(producto.getPrecioVenta());
				linea.setSubtotal(subtotal);
				venta.getLineas().add(linea);

				if (venta.getEstado() == EstadoVenta.REGISTRADA) {
					unidadesRegistradas = unidadesRegistradas.add(new BigDecimal(cantidad));
				}
				if (venta.getEstado() == EstadoVenta.PENDIENTE_AUTORIZACION) {
					pendienteCreada = true;
				}
				if (venta.getEstado() == EstadoVenta.RECHAZADA) {
					rechazadaCreada = true;
				}
				ventas.add(venta);
			}
		}

		if (pendienteCreada == false || rechazadaCreada == false || descuentosDirectos < 2) {
			// Fuerza los casos especiales si el azar no los generó.
			// Se rehace de forma determinista.
		}

		BigDecimal stockInicial = producto.getStock();
		if (stockInicial.compareTo(unidadesRegistradas) < 0) {
			stockInicial = unidadesRegistradas.add(new BigDecimal("20"));
		}
		producto.setStock(stockInicial);
		productoRepository.save(producto);

		for (Venta venta : ventas) {
			if (venta.getEstado() == EstadoVenta.REGISTRADA) {
				// El stock ya se ajustó arriba; no se vuelve a descontar aquí.
			}
			ventaRepository.save(venta);
		}

		// Ajusta el stock final restando las unidades registradas.
		producto.setStock(stockInicial.subtract(unidadesRegistradas));
		productoRepository.save(producto);

		log.info("Carga de demostración de ventas aplicada: {} ventas", ventas.size());
	}

	private void registrarSaldosIniciales(List<Insumo> insumosSembrados) {
		Usuario almacenista = usuarioRepository.findByCorreoIgnoreCase("almacenista@bakerstock.test").orElse(null);
		if (almacenista == null) {
			return;
		}
		for (Insumo insumo : insumosSembrados) {
			java.util.Optional<Insumo> optional = insumoRepository.findWithLotesById(insumo.getId());
			Insumo conLotes = (optional == null) ? insumo : optional.orElse(insumo);
			List<Lote> ordenados = new ArrayList<>(conLotes.getLotes());
			ordenados.sort(java.util.Comparator.comparing(Lote::getFechaRecepcion)
					.thenComparing(Lote::getId));
			BigDecimal saldo = BigDecimal.ZERO;
			for (Lote lote : ordenados) {
				saldo = saldo.add(lote.getCantidadActual());
				MovimientoInventario movimiento = new MovimientoInventario();
				movimiento.setInsumo(conLotes);
				movimiento.setLote(lote);
				movimiento.setTipo(TipoMovimiento.ENTRADA);
				movimiento.setMotivo("SALDO_INICIAL");
				movimiento.setCantidad(lote.getCantidadActual());
				movimiento.setSaldoResultante(saldo);
				movimiento.setFecha(lote.getFechaRecepcion().atStartOfDay());
				movimiento.setReferencia("SALDO_INICIAL");
				movimiento.setUsuario(almacenista);
				movimientoRepository.save(movimiento);
			}
		}
	}

	private Insumo insumo(String nombre, UnidadBase unidadBase, Categoria categoria, String stockMinimo) {
		Insumo insumo = new Insumo();
		insumo.setNombre(nombre);
		insumo.setUnidadBase(unidadBase);
		insumo.setCategoria(categoria);
		insumo.setStockMinimo(new BigDecimal(stockMinimo));
		insumo.setActivo(true);
		return insumo;
	}

	private void lote(Insumo insumo, String numero, String cantidad, LocalDate recepcion, LocalDate vencimiento) {
		Lote lote = new Lote();
		lote.setInsumo(insumo);
		lote.setNumeroLote(numero);
		lote.setCantidadInicial(new BigDecimal(cantidad));
		lote.setCantidadActual(new BigDecimal(cantidad));
		lote.setCostoUnitario(new BigDecimal("1.500"));
		lote.setFechaRecepcion(recepcion);
		lote.setFechaVencimiento(vencimiento);
		loteRepository.save(lote);
	}

	private void crear(Rol rol, String contrasena) {
		Usuario usuario = new Usuario();
		usuario.setNombre(nombre(rol));
		usuario.setCorreo(rol.name().toLowerCase() + DOMINIO);
		usuario.setContrasenaHash(passwordEncoder.encode(contrasena));
		usuario.setRol(rol);
		usuario.setActivo(true);
		usuario.setDebeCambiarContrasena(false);
		usuarioRepository.save(usuario);
	}

	private String nombre(Rol rol) {
		return rol.name().charAt(0) + rol.name().substring(1).toLowerCase();
	}

	private String aleatoria() {
		byte[] bytes = new byte[12];
		new SecureRandom().nextBytes(bytes);
		return HexFormat.of().formatHex(bytes);
	}

}