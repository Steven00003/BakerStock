package com.bakerstock.web;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import com.bakerstock.dominio.AccionAuditoria;
import com.bakerstock.dominio.EventoAuditoria;
import com.bakerstock.dominio.Insumo;
import com.bakerstock.dominio.Lote;
import com.bakerstock.dominio.ResultadoAuditoria;
import com.bakerstock.repositorio.EventoAuditoriaRepository;
import com.bakerstock.repositorio.InsumoRepository;

@Controller
public class InventarioValorizadoController {

	private final Clock clock;
	private final InsumoRepository insumoRepository;
	private final EventoAuditoriaRepository eventoAuditoriaRepository;

	@Value("${bakerstock.alertas.stock-bajo-producto:5}")
	private int umbralStockBajoProducto;

	private final Dinero dinero;

	public InventarioValorizadoController(Clock clock, InsumoRepository insumoRepository,
			EventoAuditoriaRepository eventoAuditoriaRepository, Dinero dinero) {
		this.clock = clock;
		this.insumoRepository = insumoRepository;
		this.eventoAuditoriaRepository = eventoAuditoriaRepository;
		this.dinero = dinero;
	}

	@GetMapping("/inventario/valorizado")
	public String valorizado(@RequestParam(name = "q", required = false) String texto,
			@RequestParam(name = "categoria", required = false) String categoria, Model model) {
		List<InsumoValorizado> filas = calcular(texto, categoria);
		BigDecimal total = filas.stream().map(InsumoValorizado::valor).reduce(BigDecimal.ZERO, BigDecimal::add);
		model.addAttribute("hoy", LocalDate.now(clock));
model.addAttribute("filas", filas);
		model.addAttribute("total", total);
		model.addAttribute("q", texto == null ? "" : texto);
		model.addAttribute("categoria", categoria == null ? "" : categoria);
		model.addAttribute("categorias", com.bakerstock.dominio.Categoria.values());
		return "inventario/valorizado";
	}

	@GetMapping("/inventario/valorizado.csv")
	@Transactional
	public ResponseEntity<byte[]> exportarCsv(@RequestParam(name = "q", required = false) String texto,
			@RequestParam(name = "categoria", required = false) String categoria, Authentication autenticacion) {
		List<InsumoValorizado> filas = calcular(texto, categoria);
		StringBuilder csv = new StringBuilder();
		csv.append(CsvExportador.fila(List.of("Insumo", "Categoría", "Unidad", "Stock utilizable", "Costo promedio", "Valor total")));
		for (InsumoValorizado fila : filas) {
			csv.append(CsvExportador.fila(List.of(
					fila.insumo().getNombre(),
					fila.insumo().getCategoria().name(),
					unidad(fila.insumo()),
					dinero.numeroPlano(fila.stock()),
					dinero.numeroPlano(fila.costoPromedio()),
					dinero.numeroPlano(fila.valor()))));
		}
		eventoAuditoriaRepository.save(EventoAuditoria.registrar(autenticacion.getName(),
				AccionAuditoria.EXPORTACION_GENERADA, ResultadoAuditoria.OK,
				"Inventario valorizado: " + filas.size() + " filas"));
		String fecha = LocalDate.now(clock).toString();
		String nombre = "inventario-valorizado-" + fecha + ".csv";
		return ResponseEntity.ok()
				.header(HttpHeaders.CONTENT_TYPE, "text/csv; charset=UTF-8")
				.header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + nombre + "\"")
				.body(CsvExportador.bytes(csv.toString()));
	}

	public static List<InsumoValorizado> calcularFilas(InsumoRepository insumoRepository, String texto, String categoria, LocalDate fecha) {
		com.bakerstock.dominio.Categoria filtro = null;
		if (categoria != null && !categoria.isBlank()) {
			try {
				filtro = com.bakerstock.dominio.Categoria.valueOf(categoria);
			} catch (IllegalArgumentException e) {
				filtro = null;
			}
		}
		String patron = (texto != null && !texto.isBlank()) ? texto.trim() : null;
		LocalDate hoy = fecha;
		List<InsumoValorizado> filas = new ArrayList<>();
		for (com.bakerstock.dominio.Insumo insumo : insumoRepository.buscar(patron, filtro)) {
			com.bakerstock.dominio.Insumo conLotes = insumoRepository.findWithLotesById(insumo.getId()).orElse(insumo);
			BigDecimal stock = conLotes.stockUtilizable(hoy);
			BigDecimal valorLotes = conLotes.getLotes().stream()
					.filter(l -> !l.estaVencido(hoy) && l.getCantidadActual().compareTo(BigDecimal.ZERO) > 0)
					.map(l -> l.getCantidadActual().multiply(l.getCostoUnitario()))
					.reduce(BigDecimal.ZERO, BigDecimal::add);
			BigDecimal costoPromedio = stock.compareTo(BigDecimal.ZERO) > 0
					? valorLotes.divide(stock, 2, RoundingMode.HALF_UP)
					: BigDecimal.ZERO;
			BigDecimal valor = stock.multiply(costoPromedio).setScale(0, RoundingMode.HALF_UP);
			filas.add(new InsumoValorizado(conLotes, stock, costoPromedio, valor));
		}
		filas.sort(Comparator.comparing(InsumoValorizado::valor).reversed()
				.thenComparing(f -> f.insumo().getNombre()));
		return filas;
	}

	private List<InsumoValorizado> calcular(String texto, String categoria) {
		return calcularFilas(insumoRepository, texto, categoria, LocalDate.now(clock));
	}

	private String unidad(com.bakerstock.dominio.Insumo insumo) {
		return insumo.getUnidadBase().name().equals("G") ? "g"
				: insumo.getUnidadBase().name().equals("ML") ? "ml" : "unidad";
	}

	public static BigDecimal calcularValorInventario(InsumoRepository insumoRepository, LocalDate fecha) {
		return calcularFilas(insumoRepository, null, null, fecha).stream()
				.map(InsumoValorizado::valor)
				.reduce(BigDecimal.ZERO, BigDecimal::add);
	}

	public record InsumoValorizado(com.bakerstock.dominio.Insumo insumo, BigDecimal stock, BigDecimal costoPromedio,
			BigDecimal valor) {
	}
}