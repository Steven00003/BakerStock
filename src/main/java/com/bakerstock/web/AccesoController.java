package com.bakerstock.web;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import com.bakerstock.dominio.EstadoOrdenCompra;
import com.bakerstock.dominio.EstadoVenta;
import com.bakerstock.dominio.Insumo;
import com.bakerstock.dominio.Lote;
import com.bakerstock.dominio.OrdenCompra;
import com.bakerstock.dominio.Produccion;
import com.bakerstock.dominio.Producto;
import com.bakerstock.dominio.Receta;
import com.bakerstock.dominio.Usuario;
import com.bakerstock.dominio.Venta;
import com.bakerstock.repositorio.ConteoFisicoRepository;
import com.bakerstock.repositorio.InsumoRepository;
import com.bakerstock.repositorio.LoteRepository;
import com.bakerstock.repositorio.MovimientoInventarioRepository;
import com.bakerstock.repositorio.OrdenCompraRepository;
import com.bakerstock.repositorio.ProduccionRepository;
import com.bakerstock.repositorio.ProductoRepository;
import com.bakerstock.repositorio.RecetaRepository;
import com.bakerstock.repositorio.UsuarioRepository;
import com.bakerstock.repositorio.VentaRepository;

@Controller
public class AccesoController {

	private final Clock clock;
	private final InsumoRepository insumoRepository;
	private final LoteRepository loteRepository;
	private final OrdenCompraRepository ordenCompraRepository;
	private final RecetaRepository recetaRepository;
	private final ProduccionRepository produccionRepository;
	private final ProductoRepository productoRepository;
	private final VentaRepository ventaRepository;
	private final ConteoFisicoRepository conteoRepository;
	private final UsuarioRepository usuarioRepository;
	private final MovimientoInventarioRepository movimientoRepository;

	@Value("${bakerstock.demo-acceso:false}")
	private boolean demoAcceso;

	@Value("${BAKERSTOCK_SEED_PASSWORD:${bakerstock.seed-password:}}")
	private String seedPassword;

	@Value("${bakerstock.alertas.stock-bajo-producto:5}")
	private int umbralStockBajoProducto;

	public AccesoController(Clock clock, InsumoRepository insumoRepository, LoteRepository loteRepository,
			OrdenCompraRepository ordenCompraRepository, RecetaRepository recetaRepository,
			ProduccionRepository produccionRepository, ProductoRepository productoRepository,
			VentaRepository ventaRepository, ConteoFisicoRepository conteoRepository,
			UsuarioRepository usuarioRepository, MovimientoInventarioRepository movimientoRepository) {
		this.clock = clock;
		this.insumoRepository = insumoRepository;
		this.loteRepository = loteRepository;
		this.ordenCompraRepository = ordenCompraRepository;
		this.recetaRepository = recetaRepository;
		this.produccionRepository = produccionRepository;
		this.productoRepository = productoRepository;
		this.ventaRepository = ventaRepository;
		this.conteoRepository = conteoRepository;
		this.usuarioRepository = usuarioRepository;
		this.movimientoRepository = movimientoRepository;
	}

	@GetMapping("/login")
	public String login(Model model) {
		boolean mostrarDemo = demoAcceso && !seedPassword.isBlank();
		model.addAttribute("demoAcceso", mostrarDemo);
		if (mostrarDemo) {
			model.addAttribute("demoPassword", seedPassword);
		}
		return "login";
	}

	@GetMapping("/")
	public String inicio(Authentication autenticacion, Model model) {
		boolean conSesion = autenticacion != null && autenticacion.isAuthenticated()
				&& !(autenticacion instanceof AnonymousAuthenticationToken);
		if (!conSesion) {
			return "aterrizaje";
		}
		Usuario usuario = usuarioRepository.findByCorreoIgnoreCase(autenticacion.getName()).orElse(null);
		model.addAttribute("usuario", usuario);
		LocalDate hoy = LocalDate.now(clock);
		LocalDate inicioMes = hoy.withDayOfMonth(1);
		LocalDate finMes = hoy.withDayOfMonth(hoy.lengthOfMonth());
		LocalDate inicioSemana = hoy.minusDays(6);

		String rol = usuario == null ? "" : usuario.getRol().name();
		model.addAttribute("rol", rol);

		if ("ADMINISTRADOR".equals(rol) || "ALMACENISTA".equals(rol)) {
			model.addAttribute("valorInventario", InventarioValorizadoController.calcularValorInventario(insumoRepository, hoy));
			model.addAttribute("perdidas", PerdidasVencimiento.calcular(
					movimientoRepository, inicioMes, inicioMes.plusMonths(1)));
		}
		if ("ADMINISTRADOR".equals(rol) || "COMPRADOR".equals(rol)) {
			model.addAttribute("stockBajo", insumoRepository.countStockBajo(hoy));
		}
		if ("ADMINISTRADOR".equals(rol) || "ALMACENISTA".equals(rol)) {
			model.addAttribute("lotesPorVencer", loteRepository.countByCantidadActualGreaterThanAndFechaVencimientoBetween(
					java.math.BigDecimal.ZERO, hoy, hoy.plusDays(3)));
			model.addAttribute("lotesVencidos", loteRepository.countByCantidadActualGreaterThanAndFechaVencimientoBefore(
					java.math.BigDecimal.ZERO, hoy));
		}
		if ("ADMINISTRADOR".equals(rol) || "PANADERO".equals(rol)) {
			model.addAttribute("produccionesMes", produccionRepository.countByFechaBetween(inicioMes, finMes));
			model.addAttribute("unidadesProducidasMes", produccionRepository.sumCantidadObtenidaByFechaBetween(inicioMes, finMes));
		}
		if ("ADMINISTRADOR".equals(rol)) {
			model.addAttribute("ventasMesCantidad", ventaRepository.countByFechaBetweenAndEstado(inicioMes, finMes, EstadoVenta.REGISTRADA));
			model.addAttribute("ventasMesTotal", java.util.Optional.ofNullable(
					ventaRepository.sumTotalByFechaBetweenAndEstado(inicioMes, finMes, EstadoVenta.REGISTRADA))
					.orElse(BigDecimal.ZERO));
			model.addAttribute("ventasPendientes", ventaRepository.countByEstado(EstadoVenta.PENDIENTE_AUTORIZACION));
			model.addAttribute("productosSinPrecio", productoRepository.countByStockGreaterThanAndPrecioVentaLessThanEqual(
					BigDecimal.ZERO, BigDecimal.ZERO));
			productoRepository.findFirstByStockGreaterThanAndPrecioVentaLessThanEqualOrderByNombreAsc(
					BigDecimal.ZERO, BigDecimal.ZERO)
					.ifPresent(p -> model.addAttribute("productoSinPrecioId", p.getId()));
		}
		if ("COMPRADOR".equals(rol)) {
			model.addAttribute("ordenesPendientes", ordenCompraRepository.countByEstado(EstadoOrdenCompra.PENDIENTE_AUTORIZACION));
			model.addAttribute("ordenesRecibidas", ordenCompraRepository.countByEstado(EstadoOrdenCompra.RECIBIDA));
		}
		if ("ALMACENISTA".equals(rol)) {
			model.addAttribute("conteosMes", conteoRepository.countByFechaBetween(inicioMes, finMes));
		}
		if ("PANADERO".equals(rol)) {
			Produccion ultima = produccionRepository.findAllByOrderByFechaDescIdDesc().stream().findFirst().orElse(null);
			model.addAttribute("costoUltimaProduccion", ultima == null ? null : ultima.getCostoUnitario());
			BigDecimal stockProductos = productoRepository.findAllByOrderByNombreAsc().stream()
					.map(Producto::getStock).reduce(java.math.BigDecimal.ZERO, java.math.BigDecimal::add);
			model.addAttribute("stockProductos", stockProductos);
		}
		if ("CAJERO".equals(rol)) {
			Usuario cajero = usuario;
			model.addAttribute("ventasHoyCantidad", ventaRepository.countByCajeroAndFechaBetweenAndEstado(cajero, hoy, hoy, EstadoVenta.REGISTRADA));
			model.addAttribute("ventasHoyTotal", ventaRepository.sumTotalByCajeroAndFechaBetweenAndEstado(cajero, hoy, hoy, EstadoVenta.REGISTRADA));
			model.addAttribute("ventasMesCantidad", ventaRepository.countByCajeroAndFechaBetweenAndEstado(cajero, inicioMes, finMes, EstadoVenta.REGISTRADA));
			model.addAttribute("ventasMesTotal", ventaRepository.sumTotalByCajeroAndFechaBetweenAndEstado(cajero, inicioMes, finMes, EstadoVenta.REGISTRADA));
			BigDecimal stockProductos = productoRepository.findAllByOrderByNombreAsc().stream()
					.map(Producto::getStock).reduce(java.math.BigDecimal.ZERO, java.math.BigDecimal::add);
			model.addAttribute("stockProductos", stockProductos);
		}

		// Gráficas
		if ("ADMINISTRADOR".equals(rol)) {
			model.addAttribute("ventasUltimos7Dias", crearSerieVentas(null, inicioSemana, hoy));
			model.addAttribute("lotesPorEstado", crearLotesPorEstado(hoy));
			model.addAttribute("topInsumosValor", crearTopInsumos(hoy));
		}
		if ("COMPRADOR".equals(rol)) {
			model.addAttribute("ordenesPorEstado", crearOrdenesPorEstado());
		}
		if ("ALMACENISTA".equals(rol)) {
			model.addAttribute("lotesPorEstado", crearLotesPorEstado(hoy));
		}
		if ("PANADERO".equals(rol)) {
			model.addAttribute("produccionesPorReceta", crearProduccionesPorReceta(inicioMes, finMes));
		}
		if ("CAJERO".equals(rol)) {
			model.addAttribute("ventasUltimos7Dias", crearSerieVentas(usuario, inicioSemana, hoy));
		}

		return "inicio";
	}

	@GetMapping("/acceso-denegado")
	public String accesoDenegado() {
		return "error/403";
	}

	private List<PuntoGrafica> crearSerieVentas(Usuario cajero, LocalDate desde, LocalDate hasta) {
		Map<LocalDate, BigDecimal> totales = new HashMap<>();
		for (int i = 0; i <= 6; i++) {
			totales.put(desde.plusDays(i), BigDecimal.ZERO);
		}
		List<Object[]> filas = (cajero == null)
				? ventaRepository.sumarTotalesPorFechaBetweenAndEstado(desde, hasta, EstadoVenta.REGISTRADA)
				: ventaRepository.sumarTotalesPorFechaByCajeroBetweenAndEstado(cajero, desde, hasta, EstadoVenta.REGISTRADA);
		for (Object[] fila : filas) {
			LocalDate fecha = (LocalDate) fila[0];
			BigDecimal total = (BigDecimal) fila[1];
			totales.put(fecha, total);
		}
		BigDecimal maximo = totales.values().stream().max(BigDecimal::compareTo).orElse(BigDecimal.ZERO);
		List<PuntoGrafica> resultado = new ArrayList<>();
		for (LocalDate fecha = desde; !fecha.isAfter(hasta); fecha = fecha.plusDays(1)) {
			BigDecimal valor = totales.getOrDefault(fecha, BigDecimal.ZERO);
			int porcentaje = maximo.compareTo(BigDecimal.ZERO) > 0
					? Math.max(valor.multiply(new BigDecimal("100")).divide(maximo, 0, java.math.RoundingMode.HALF_UP).intValue(), 2)
					: 0;
			resultado.add(new PuntoGrafica(fecha.toString(), valor, porcentaje));
		}
		return resultado;
	}

	private List<LoteEstado> crearLotesPorEstado(LocalDate hoy) {
		List<LoteEstado> resultado = new ArrayList<>();
		long vencidos = loteRepository.countByCantidadActualGreaterThanAndFechaVencimientoBefore(java.math.BigDecimal.ZERO, hoy);
		long porVencer = loteRepository.countByCantidadActualGreaterThanAndFechaVencimientoBetween(java.math.BigDecimal.ZERO, hoy, hoy.plusDays(3));
		long vigentes = loteRepository.count() - vencidos - porVencer;
		long maximo = Math.max(Math.max(vigentes, porVencer), vencidos);
		resultado.add(new LoteEstado("Vigente", Math.max(vigentes, 0), porcentaje(vigentes, maximo)));
		resultado.add(new LoteEstado("Por vencer", porVencer, porcentaje(porVencer, maximo)));
		resultado.add(new LoteEstado("Vencido", vencidos, porcentaje(vencidos, maximo)));
		return resultado;
	}

	private List<InsumoValor> crearTopInsumos(LocalDate hoy) {
		List<InventarioValorizadoController.InsumoValorizado> filas = InventarioValorizadoController.calcularFilas(insumoRepository, null, null, hoy).stream()
				.sorted((a, b) -> b.valor().compareTo(a.valor()))
				.limit(5)
				.collect(Collectors.toList());
		BigDecimal maximo = filas.stream().map(InventarioValorizadoController.InsumoValorizado::valor)
				.max(BigDecimal::compareTo).orElse(BigDecimal.ZERO);
		List<InsumoValor> resultado = new ArrayList<>();
		for (InventarioValorizadoController.InsumoValorizado fila : filas) {
			resultado.add(new InsumoValor(fila.insumo().getNombre(), fila.valor(),
					porcentaje(fila.valor(), maximo)));
		}
		return resultado;
	}

	private List<OrdenEstado> crearOrdenesPorEstado() {
		List<OrdenEstado> resultado = new ArrayList<>();
		long pendiente = ordenCompraRepository.countByEstado(EstadoOrdenCompra.PENDIENTE_AUTORIZACION);
		long recibida = ordenCompraRepository.countByEstado(EstadoOrdenCompra.RECIBIDA);
		long maximo = Math.max(pendiente, recibida);
		resultado.add(new OrdenEstado("Pendiente", pendiente, porcentaje(pendiente, maximo)));
		resultado.add(new OrdenEstado("Recibida", recibida, porcentaje(recibida, maximo)));
		return resultado;
	}

	private List<ProduccionReceta> crearProduccionesPorReceta(LocalDate desde, LocalDate hasta) {
		Map<String, BigDecimal> unidades = new LinkedHashMap<>();
		for (Produccion produccion : produccionRepository.findAllByOrderByFechaDescIdDesc()) {
			if (produccion.getFecha().isBefore(desde) || produccion.getFecha().isAfter(hasta)) {
				continue;
			}
			String nombre = produccion.getReceta().getNombre();
			unidades.merge(nombre, produccion.getCantidadObtenida(), BigDecimal::add);
		}
		BigDecimal maximo = unidades.values().stream().max(BigDecimal::compareTo).orElse(BigDecimal.ZERO);
		List<ProduccionReceta> resultado = new ArrayList<>();
		for (Map.Entry<String, BigDecimal> entry : unidades.entrySet()) {
			int porcentaje = maximo.compareTo(BigDecimal.ZERO) > 0
					? Math.max(entry.getValue().multiply(new BigDecimal("100")).divide(maximo, 0, java.math.RoundingMode.HALF_UP).intValue(), 2)
					: 0;
			resultado.add(new ProduccionReceta(entry.getKey(), entry.getValue(), porcentaje));
		}
		return resultado;
	}

	private int porcentaje(long valor, long maximo) {
		if (valor <= 0 || maximo <= 0) {
			return 0;
		}
		return Math.max((int) Math.round(valor * 100.0 / maximo), 2);
	}

	private int porcentaje(BigDecimal valor, BigDecimal maximo) {
		if (valor == null || valor.signum() <= 0 || maximo == null || maximo.signum() <= 0) {
			return 0;
		}
		int calculado = valor.multiply(new BigDecimal("100"))
				.divide(maximo, 0, java.math.RoundingMode.HALF_UP).intValue();
		return Math.max(calculado, 2);
	}

	public static class PuntoGrafica {
		private final String etiqueta;
		private final BigDecimal valor;
		private final int porcentaje;

		public PuntoGrafica(String etiqueta, BigDecimal valor, int porcentaje) {
			this.etiqueta = etiqueta;
			this.valor = valor;
			this.porcentaje = porcentaje;
		}

		public String getEtiqueta() {
			return etiqueta;
		}

		public BigDecimal getValor() {
			return valor;
		}

		public int getPorcentaje() {
			return porcentaje;
		}
	}

	public static class LoteEstado {
		private final String etiqueta;
		private final long cantidad;
		private final int porcentaje;

		public LoteEstado(String etiqueta, long cantidad, int porcentaje) {
			this.etiqueta = etiqueta;
			this.cantidad = cantidad;
			this.porcentaje = porcentaje;
		}

		public String getEtiqueta() {
			return etiqueta;
		}

		public long getCantidad() {
			return cantidad;
		}

		public int getPorcentaje() {
			return porcentaje;
		}
	}

	public static class InsumoValor {
		private final String nombre;
		private final BigDecimal valor;
		private final int porcentaje;

		public InsumoValor(String nombre, BigDecimal valor, int porcentaje) {
			this.nombre = nombre;
			this.valor = valor;
			this.porcentaje = porcentaje;
		}

		public String getNombre() {
			return nombre;
		}

		public BigDecimal getValor() {
			return valor;
		}

		public int getPorcentaje() {
			return porcentaje;
		}
	}

	public static class OrdenEstado {
		private final String etiqueta;
		private final long cantidad;
		private final int porcentaje;

		public OrdenEstado(String etiqueta, long cantidad, int porcentaje) {
			this.etiqueta = etiqueta;
			this.cantidad = cantidad;
			this.porcentaje = porcentaje;
		}

		public String getEtiqueta() {
			return etiqueta;
		}

		public long getCantidad() {
			return cantidad;
		}

		public int getPorcentaje() {
			return porcentaje;
		}
	}

	public static class ProduccionReceta {
		private final String receta;
		private final BigDecimal unidades;
		private final int porcentaje;

		public ProduccionReceta(String receta, BigDecimal unidades, int porcentaje) {
			this.receta = receta;
			this.unidades = unidades;
			this.porcentaje = porcentaje;
		}

		public String getReceta() {
			return receta;
		}

		public BigDecimal getUnidades() {
			return unidades;
		}

		public int getPorcentaje() {
			return porcentaje;
		}
	}
}