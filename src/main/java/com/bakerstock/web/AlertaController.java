package com.bakerstock.web;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import com.bakerstock.dominio.EstadoVenta;
import com.bakerstock.dominio.Insumo;
import com.bakerstock.dominio.Lote;
import com.bakerstock.dominio.Producto;
import com.bakerstock.repositorio.InsumoRepository;
import com.bakerstock.repositorio.LoteRepository;
import com.bakerstock.repositorio.MovimientoInventarioRepository;
import com.bakerstock.repositorio.ProductoRepository;
import com.bakerstock.repositorio.VentaRepository;

@Controller
public class AlertaController {

	private final Clock clock;
	private final InsumoRepository insumoRepository;
	private final LoteRepository loteRepository;
	private final ProductoRepository productoRepository;
	private final VentaRepository ventaRepository;
	private final MovimientoInventarioRepository movimientoRepository;
	private final int diasCritico;
	private final int diasAlerta;

	@Value("${bakerstock.alertas.stock-bajo-producto:5}")
	private int umbralStockBajoProducto;

	public AlertaController(Clock clock, InsumoRepository insumoRepository, LoteRepository loteRepository,
			ProductoRepository productoRepository, VentaRepository ventaRepository,
			MovimientoInventarioRepository movimientoRepository,
			@Value("${bakerstock.cobertura.dias-critico:7}") int diasCritico,
			@Value("${bakerstock.cobertura.dias-alerta:14}") int diasAlerta) {
		this.clock = clock;
		this.insumoRepository = insumoRepository;
		this.loteRepository = loteRepository;
		this.productoRepository = productoRepository;
		this.ventaRepository = ventaRepository;
		this.movimientoRepository = movimientoRepository;
		this.diasCritico = diasCritico;
		this.diasAlerta = diasAlerta;
	}

	@GetMapping("/alertas")
	public String alertas(Authentication autenticacion, Model model) {
		LocalDate hoy = LocalDate.now(clock);
		boolean cajero = esCajero(autenticacion);

		List<Insumo> stockBajo = List.of();
		List<Lote> porVencer = List.of();
		List<Producto> productosBajos = List.of();
		List<Producto> productosSinPrecio = productoRepository.findAllByOrderByNombreAsc().stream()
				.filter(p -> p.getStock().compareTo(BigDecimal.ZERO) > 0
						&& p.getPrecioVenta().compareTo(BigDecimal.ZERO) <= 0)
				.toList();

		if (cajero) {
			productosBajos = productoRepository.findByStockLessThanEqualOrderByNombreAsc(new BigDecimal(umbralStockBajoProducto));
		} else {
			stockBajo = insumoRepository.findAllByOrderByNombreAsc().stream()
					.filter(insumo -> esStockBajo(insumo, hoy))
					.sorted(Comparator.comparing((Insumo insumo) -> insumo.getStockMinimo().subtract(insumo.stockUtilizable(hoy)))
							.reversed())
					.toList();
			porVencer = loteRepository.findByCantidadActualGreaterThanAndFechaVencimientoBetween(
					BigDecimal.ZERO, hoy, hoy.plusDays(3)).stream()
					.filter(lote -> esPorVencer(lote, hoy))
					.sorted(Comparator.comparing(Lote::getFechaVencimiento).thenComparing(Lote::getId))
					.toList();
		}

		List<Insumo> insumosCobertura = List.of();
		Map<Long, CoberturaStock.Cobertura> coberturas = Map.of();
		if (!cajero) {
			insumosCobertura = stockBajo;
			coberturas = CoberturaStock.calcular(
					insumosCobertura, movimientoRepository, hoy, diasCritico, diasAlerta);
		}

		model.addAttribute("stockBajo", stockBajo);
		model.addAttribute("porVencer", porVencer);
		model.addAttribute("insumosCobertura", insumosCobertura);
		model.addAttribute("coberturas", coberturas);
		model.addAttribute("productosBajos", productosBajos);
		model.addAttribute("productosSinPrecio", productosSinPrecio);
		model.addAttribute("cajero", cajero);
		model.addAttribute("umbralStockBajoProducto", umbralStockBajoProducto);
		int cantidadAlertas = calcularCantidad(autenticacion, insumoRepository, loteRepository, productoRepository, umbralStockBajoProducto, hoy);
		if (esAdministrador(autenticacion)) {
			cantidadAlertas += (int) ventaRepository.countByEstado(EstadoVenta.PENDIENTE_AUTORIZACION);
		}
		model.addAttribute("alertasCount", cantidadAlertas);
		model.addAttribute("hoy", hoy);
		return "alertas";
	}

	public static boolean esStockBajo(Insumo insumo, LocalDate hoy) {
		return insumo.stockUtilizable(hoy).compareTo(insumo.getStockMinimo()) <= 0;
	}

	public static boolean esPorVencer(Lote lote, LocalDate hoy) {
		long dias = ChronoUnit.DAYS.between(hoy, lote.getFechaVencimiento());
		return dias >= 0 && dias <= 3 && lote.getCantidadActual().compareTo(BigDecimal.ZERO) > 0;
	}

	public static int calcularCantidad(Authentication autenticacion, InsumoRepository insumoRepository,
			LoteRepository loteRepository, ProductoRepository productoRepository, int umbral, LocalDate hoy) {
		if (autenticacion == null || !autenticacion.isAuthenticated() || esAnonimo(autenticacion)) {
			return 0;
		}
		if (esCajero(autenticacion)) {
			return (int) (productoRepository.countByStockLessThanEqual(new BigDecimal(umbral))
					+ productoRepository.countByStockGreaterThanAndPrecioVentaLessThanEqual(BigDecimal.ZERO, BigDecimal.ZERO));
		}
		long stockBajo = insumoRepository.countStockBajo(hoy);
		long porVencer = loteRepository.countByCantidadActualGreaterThanAndFechaVencimientoBetween(
				BigDecimal.ZERO, hoy, hoy.plusDays(3));
		long sinPrecio = productoRepository.countByStockGreaterThanAndPrecioVentaLessThanEqual(BigDecimal.ZERO, BigDecimal.ZERO);
		return (int) (stockBajo + porVencer + sinPrecio);
	}

	private static boolean esCajero(Authentication autenticacion) {
		return autenticacion.getAuthorities().stream()
				.map(GrantedAuthority::getAuthority)
				.anyMatch("ROLE_CAJERO"::equals);
	}

	private static boolean esAdministrador(Authentication autenticacion) {
		return autenticacion != null && autenticacion.isAuthenticated()
				&& autenticacion.getAuthorities().stream().anyMatch(a -> "ROLE_ADMINISTRADOR".equals(a.getAuthority()));
	}

	private static boolean esAnonimo(Authentication autenticacion) {
		return autenticacion.getAuthorities().stream()
				.map(GrantedAuthority::getAuthority)
				.anyMatch("ROLE_ANONYMOUS"::equals);
	}
}