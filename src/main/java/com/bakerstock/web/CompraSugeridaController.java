package com.bakerstock.web;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.util.UriComponentsBuilder;

import com.bakerstock.dominio.EstadoOrdenCompra;
import com.bakerstock.dominio.Insumo;
import com.bakerstock.dominio.Lote;
import com.bakerstock.repositorio.InsumoRepository;
import com.bakerstock.repositorio.LoteRepository;
import com.bakerstock.repositorio.OrdenCompraRepository;

@Controller
public class CompraSugeridaController {

	private final Clock clock;
	private final InsumoRepository insumoRepository;
	private final LoteRepository loteRepository;
	private final OrdenCompraRepository ordenCompraRepository;
	private final Dinero dinero;

	@Value("${bakerstock.compras.factor-objetivo:2}")
	private BigDecimal factorObjetivo;

	public CompraSugeridaController(Clock clock, InsumoRepository insumoRepository,
			LoteRepository loteRepository, OrdenCompraRepository ordenCompraRepository, Dinero dinero) {
		this.clock = clock;
		this.insumoRepository = insumoRepository;
		this.loteRepository = loteRepository;
		this.ordenCompraRepository = ordenCompraRepository;
		this.dinero = dinero;
	}

	@GetMapping("/compras/sugerida")
	public String sugerida(Authentication autenticacion, Model model) {
		LocalDate hoy = LocalDate.now(clock);
		Map<Long, Lote> ultimosLotes = loteRepository.findUltimosPorInsumo().stream()
				.collect(Collectors.toMap(lote -> lote.getInsumo().getId(), Function.identity(), (a, b) -> a));
		Map<Long, Long> ordenesEnCurso = new HashMap<>();
		for (Object[] fila : ordenCompraRepository.findInsumosConOrdenEnCurso(
				List.of(EstadoOrdenCompra.PENDIENTE_AUTORIZACION, EstadoOrdenCompra.AUTORIZADA))) {
			Long insumoId = ((Number) fila[0]).longValue();
			Long ordenId = ((Number) fila[1]).longValue();
			ordenesEnCurso.putIfAbsent(insumoId, ordenId);
		}

		Map<Long, GrupoSugerencia> agrupados = new LinkedHashMap<>();
		for (Insumo insumo : insumoRepository.findAllByOrderByNombreAsc()) {
			if (!insumo.isActivo() || insumo.getStockMinimo().compareTo(BigDecimal.ZERO) <= 0
					|| !AlertaController.esStockBajo(insumo, hoy)) {
				continue;
			}

			Lote ultimo = ultimosLotes.get(insumo.getId());
			Long proveedorId = ultimo != null && ultimo.getProveedor() != null ? ultimo.getProveedor().getId() : null;
			String proveedorNombre = ultimo != null && ultimo.getProveedor() != null
					? ultimo.getProveedor().getNombre() : "Sin proveedor";
			BigDecimal costo = ultimo != null ? ultimo.getCostoUnitario() : null;
			BigDecimal stock = insumo.stockUtilizable(hoy);
			BigDecimal cantidad = insumo.getStockMinimo().multiply(factorObjetivo)
					.subtract(stock).setScale(0, RoundingMode.CEILING);
			BigDecimal subtotal = costo != null ? cantidad.multiply(costo) : BigDecimal.ZERO;
			FilaSugerencia fila = new FilaSugerencia(insumo, stock, insumo.getStockMinimo(), cantidad,
					costo, subtotal, proveedorId, ordenesEnCurso.get(insumo.getId()));

			GrupoSugerencia grupo = agrupados.computeIfAbsent(proveedorId,
					clave -> new GrupoSugerencia(clave, proveedorNombre));
			grupo.agregar(fila);
		}

		List<GrupoSugerencia> grupos = agrupados.values().stream()
				.sorted(ComparadorGrupos.INSTANCIA)
				.peek(grupo -> grupo.setUrlPreparacion(urlPreparacion(grupo)))
				.toList();
		model.addAttribute("grupos", grupos);
		model.addAttribute("puedePreparar", esComprador(autenticacion));
		model.addAttribute("factorObjetivo", dinero.numeroPlano(factorObjetivo));
		return "compras/sugerida";
	}

	private String urlPreparacion(GrupoSugerencia grupo) {
		UriComponentsBuilder constructor = UriComponentsBuilder.fromPath("/compras/nueva");
		if (grupo.getProveedorId() != null) {
			constructor.queryParam("proveedorId", grupo.getProveedorId());
		}
		for (FilaSugerencia fila : grupo.getFilas()) {
			constructor.queryParam("insumoId", fila.insumo().getId())
					.queryParam("cantidad", dinero.numeroPlano(fila.cantidad()))
					.queryParam("costoUnitario",
							fila.costoUnitario() != null ? dinero.numeroPlano(fila.costoUnitario()) : "0");
		}
		return constructor.build().encode().toUriString();
	}

	private static boolean esComprador(Authentication autenticacion) {
		return autenticacion != null && autenticacion.getAuthorities().stream()
				.map(GrantedAuthority::getAuthority)
				.anyMatch("ROLE_COMPRADOR"::equals);
	}

	private static final class ComparadorGrupos implements Comparator<GrupoSugerencia> {
		private static final ComparadorGrupos INSTANCIA = new ComparadorGrupos();

		@Override
		public int compare(GrupoSugerencia a, GrupoSugerencia b) {
			if (a.isSinProveedor() != b.isSinProveedor()) {
				return a.isSinProveedor() ? 1 : -1;
			}
			return a.getNombre().compareToIgnoreCase(b.getNombre());
		}
	}

	public record FilaSugerencia(Insumo insumo, BigDecimal stock, BigDecimal minimo, BigDecimal cantidad,
			BigDecimal costoUnitario, BigDecimal subtotal, Long proveedorId, Long ordenEnCursoId) {
	}

	public static class GrupoSugerencia {
		private final Long proveedorId;
		private final String nombre;
		private final List<FilaSugerencia> filas = new ArrayList<>();
		private BigDecimal total = BigDecimal.ZERO;
		private String urlPreparacion;

		private GrupoSugerencia(Long proveedorId, String nombre) {
			this.proveedorId = proveedorId;
			this.nombre = nombre;
		}

		private void agregar(FilaSugerencia fila) {
			filas.add(fila);
			total = total.add(fila.subtotal() == null ? BigDecimal.ZERO : fila.subtotal());
		}

		public Long getProveedorId() {
			return proveedorId;
		}

		public String getNombre() {
			return nombre;
		}

		public boolean isSinProveedor() {
			return proveedorId == null;
		}

		public List<FilaSugerencia> getFilas() {
			return filas;
		}

		public BigDecimal getTotal() {
			return total;
		}

		public String getUrlPreparacion() {
			return urlPreparacion;
		}

		private void setUrlPreparacion(String urlPreparacion) {
			this.urlPreparacion = urlPreparacion;
		}
	}
}
