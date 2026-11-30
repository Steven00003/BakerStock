package com.bakerstock.web;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.server.ResponseStatusException;

import com.bakerstock.dominio.ConteoFisico;
import com.bakerstock.dominio.Insumo;
import com.bakerstock.dominio.Lote;
import com.bakerstock.dominio.MovimientoInventario;
import com.bakerstock.dominio.OrdenCompra;
import com.bakerstock.dominio.Produccion;
import com.bakerstock.dominio.Proveedor;
import com.bakerstock.dominio.Receta;
import com.bakerstock.dominio.TipoMovimiento;
import com.bakerstock.repositorio.ConteoFisicoRepository;
import com.bakerstock.repositorio.InsumoRepository;
import com.bakerstock.repositorio.LoteRepository;
import com.bakerstock.repositorio.MovimientoInventarioRepository;
import com.bakerstock.repositorio.OrdenCompraRepository;
import com.bakerstock.repositorio.ProduccionRepository;
import com.bakerstock.repositorio.ProveedorRepository;
import com.bakerstock.repositorio.RecetaRepository;

/**
 * Trazabilidad de un lote. La vista se calcula a partir de los movimientos de
 * inventario existentes: no hay entidades ni columnas nuevas (ADR-011 y ADR-012).
 */
@Controller
public class TrazabilidadLoteController {

	private final LoteRepository loteRepository;
	private final InsumoRepository insumoRepository;
	private final ProveedorRepository proveedorRepository;
	private final MovimientoInventarioRepository movimientoRepository;
	private final OrdenCompraRepository ordenCompraRepository;
	private final ProduccionRepository produccionRepository;
	private final ConteoFisicoRepository conteoRepository;
	private final RecetaRepository recetaRepository;

	public TrazabilidadLoteController(LoteRepository loteRepository, InsumoRepository insumoRepository,
			ProveedorRepository proveedorRepository, MovimientoInventarioRepository movimientoRepository,
			OrdenCompraRepository ordenCompraRepository, ProduccionRepository produccionRepository,
			ConteoFisicoRepository conteoRepository, RecetaRepository recetaRepository) {
		this.loteRepository = loteRepository;
		this.insumoRepository = insumoRepository;
		this.proveedorRepository = proveedorRepository;
		this.movimientoRepository = movimientoRepository;
		this.ordenCompraRepository = ordenCompraRepository;
		this.produccionRepository = produccionRepository;
		this.conteoRepository = conteoRepository;
		this.recetaRepository = recetaRepository;
	}

	@GetMapping("/lotes/{id}/trazabilidad")
	public String trazabilidad(@PathVariable Long id, Model model) {
		Lote lote = loteRepository.findById(id)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));

		Long insumoId = lote.getInsumo().getId();
		Long proveedorId = lote.getProveedor() == null ? null : lote.getProveedor().getId();
		Insumo insumo = insumoRepository.findWithLotesById(insumoId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
		Proveedor proveedor = proveedorId == null ? null : proveedorRepository.findById(proveedorId).orElse(null);

		List<MovimientoInventario> movimientos = movimientoRepository.findByInsumoOrderByFechaAscIdAsc(insumo)
				.stream()
				.filter(m -> m.getLote() != null && id.equals(m.getLote().getId()))
				.toList();

		Set<Long> idsOrden = new HashSet<>();
		Set<Long> idsProduccion = new HashSet<>();
		Set<Long> idsConteo = new HashSet<>();
		Set<Long> idsReceta = new HashSet<>();
		Set<Long> idsProveedor = new HashSet<>();
		for (MovimientoInventario movimiento : movimientos) {
			Long idOrden = idDeReferencia(movimiento.getReferencia(), "OC-");
			Long idProduccion = idDeReferencia(movimiento.getReferencia(), "PRODUCCION:");
			Long idConteo = idDeReferencia(movimiento.getReferencia(), "CONTEO:");
			if (idOrden != null) {
				idsOrden.add(idOrden);
			}
			if (idProduccion != null) {
				idsProduccion.add(idProduccion);
			}
			if (idConteo != null) {
				idsConteo.add(idConteo);
			}
		}
		if (proveedorId != null) {
			idsProveedor.add(proveedorId);
		}

		Map<Long, OrdenCompra> ordenes = new HashMap<>();
		for (OrdenCompra orden : ordenCompraRepository.findAllById(idsOrden)) {
			ordenes.put(orden.getId(), orden);
			if (orden.getProveedor() != null) {
				idsProveedor.add(orden.getProveedor().getId());
			}
		}
		Map<Long, Produccion> producciones = new HashMap<>();
		for (Produccion produccion : produccionRepository.findAllById(idsProduccion)) {
			producciones.put(produccion.getId(), produccion);
			if (produccion.getReceta() != null) {
				idsReceta.add(produccion.getReceta().getId());
			}
		}
		Map<Long, ConteoFisico> conteos = new HashMap<>();
		for (ConteoFisico conteo : conteoRepository.findAllById(idsConteo)) {
			conteos.put(conteo.getId(), conteo);
		}
		Map<Long, String> nombresRecetas = new HashMap<>();
		for (Receta receta : recetaRepository.findAllById(idsReceta)) {
			nombresRecetas.put(receta.getId(), receta.getNombre());
		}
		Map<Long, String> nombresProveedores = new HashMap<>();
		for (Proveedor proveedorReferenciado : proveedorRepository.findAllById(idsProveedor)) {
			nombresProveedores.put(proveedorReferenciado.getId(), proveedorReferenciado.getNombre());
		}

		List<EventoLinea> eventos = new ArrayList<>();
		Map<Long, ConsumoProduccion> consumos = new LinkedHashMap<>();
		BigDecimal saldo = BigDecimal.ZERO;
		BigDecimal totalConsumido = BigDecimal.ZERO;

		for (MovimientoInventario movimiento : movimientos) {
			BigDecimal variacion = variacion(movimiento, conteos);
			saldo = saldo.add(variacion);
			EventoLinea evento = construirEvento(movimiento, variacion, saldo, ordenes, producciones,
					conteos, nombresRecetas, nombresProveedores);
			eventos.add(evento);

			Long idProduccion = idDeReferencia(movimiento.getReferencia(), "PRODUCCION:");
			if (idProduccion != null && variacion.signum() < 0) {
				BigDecimal consumido = variacion.abs();
				totalConsumido = totalConsumido.add(consumido);
				ConsumoProduccion acumulado = consumos.get(idProduccion);
				if (acumulado == null) {
					Produccion produccion = producciones.get(idProduccion);
					consumos.put(idProduccion, new ConsumoProduccion(
							produccion == null ? "Producción #" + idProduccion : nombresRecetas.getOrDefault(produccion.getReceta().getId(), "Receta"),
							produccion == null ? "" : FormatoCantidad.fecha(produccion.getFecha()),
							consumido,
							produccion == null ? BigDecimal.ZERO : produccion.getCantidadObtenida(),
							"/produccion/" + idProduccion));
				} else {
					acumulado.sumaConsumido(consumido);
				}
			}
		}

		model.addAttribute("lote", lote);
		model.addAttribute("insumo", insumo);
		model.addAttribute("proveedorLote", proveedor);
		model.addAttribute("eventos", eventos);
		model.addAttribute("consumos", new ArrayList<>(consumos.values()));
		model.addAttribute("totalConsumido", totalConsumido);
		model.addAttribute("costoConsumido", totalConsumido.multiply(lote.getCostoUnitario()));
		return "lotes/trazabilidad";
	}

	private BigDecimal variacion(MovimientoInventario movimiento, Map<Long, ConteoFisico> conteos) {
		BigDecimal cantidad = movimiento.getCantidad() == null ? BigDecimal.ZERO : movimiento.getCantidad();
		if (movimiento.getTipo() == TipoMovimiento.ENTRADA) {
			return cantidad;
		}
		if (movimiento.getTipo() == TipoMovimiento.SALIDA) {
			return cantidad.negate();
		}
		Long idConteo = idDeReferencia(movimiento.getReferencia(), "CONTEO:");
		if ("CONTEO".equals(movimiento.getMotivo()) && idConteo != null) {
			ConteoFisico conteo = conteos.get(idConteo);
			if (conteo != null && conteo.getDiferencia() != null && conteo.getDiferencia().signum() < 0) {
				return cantidad.negate();
			}
			return cantidad;
		}
		return cantidad.negate();
	}

	private EventoLinea construirEvento(MovimientoInventario movimiento, BigDecimal variacion, BigDecimal saldo,
			Map<Long, OrdenCompra> ordenes, Map<Long, Produccion> producciones,
			Map<Long, ConteoFisico> conteos, Map<Long, String> nombresRecetas,
			Map<Long, String> nombresProveedores) {
		LocalDate fecha = movimiento.getFecha() == null ? null : movimiento.getFecha().toLocalDate();
		String referencia = movimiento.getReferencia();
		String titulo;
		String descripcion = "";
		String enlace = null;
		String enlaceTexto = null;
		String claseChip;
		String icono;

		Long idOrden = idDeReferencia(referencia, "OC-");
		Long idProduccion = idDeReferencia(referencia, "PRODUCCION:");
		Long idConteo = idDeReferencia(referencia, "CONTEO:");

		if ("SALDO_INICIAL".equals(referencia)) {
			titulo = "Saldo inicial";
			descripcion = "Saldo sembrado en el inventario, sin orden de compra asociada.";
			claseChip = "chip chip--verde";
			icono = "bi bi-seedling";
		} else if (idOrden != null) {
			OrdenCompra orden = ordenes.get(idOrden);
			String nombreProveedor = orden == null || orden.getProveedor() == null
					? "-"
					: nombresProveedores.getOrDefault(orden.getProveedor().getId(), "-");
			titulo = "Recepción de compra";
			descripcion = "Proveedor: " + nombreProveedor + " ·recibido el "
					+ FormatoCantidad.fecha(fecha);
			enlace = "/compras/" + idOrden;
			enlaceTexto = "Ver orden #" + idOrden;
			claseChip = "chip chip--verde";
			icono = "bi bi-box-arrow-in-down";
		} else if (idProduccion != null) {
			Produccion produccion = producciones.get(idProduccion);
			String nombreReceta = produccion == null || produccion.getReceta() == null
					? "Receta"
					: nombresRecetas.getOrDefault(produccion.getReceta().getId(), "Receta");
			titulo = "Producción";
			descripcion = "Receta: " + nombreReceta + " ·producción #" + idProduccion;
			enlace = "/produccion/" + idProduccion;
			enlaceTexto = "Ver producción #" + idProduccion;
			claseChip = "chip chip--rojo";
			icono = "bi bi-oven";
		} else if ("CAUSA:VENCIMIENTO".equals(referencia) || "RETIRO".equals(movimiento.getMotivo())) {
			titulo = "Retiro por vencimiento";
			descripcion = "Retiro del lote por vencimiento.";
			claseChip = "chip chip--rojo";
			icono = "bi bi-exclamation-octagon";
		} else if (idConteo != null) {
			ConteoFisico conteo = conteos.get(idConteo);
			String diferencia = conteo == null || conteo.getDiferencia() == null
					? "0"
					: FormatoCantidad.numero(conteo.getDiferencia());
			titulo = "Ajuste de conteo";
			descripcion = "Conteo #" + idConteo + " ·diferencia " + diferencia;
			enlace = "/inventario/conteos/" + idConteo;
			enlaceTexto = "Ver conteo #" + idConteo;
			claseChip = "chip chip--ambar";
			icono = "bi bi-clipboard-check";
		} else {
			titulo = movimiento.getTipo() == TipoMovimiento.ENTRADA ? "Entrada" : "Salida";
			descripcion = movimiento.getMotivo() == null ? "" : movimiento.getMotivo();
			claseChip = movimiento.getTipo() == TipoMovimiento.ENTRADA ? "chip chip--verde" : "chip chip--rojo";
			icono = movimiento.getTipo() == TipoMovimiento.ENTRADA ? "bi bi-arrow-down-circle" : "bi bi-arrow-up-circle";
		}

		return new EventoLinea(titulo, descripcion, fecha, variacion, saldo, claseChip, icono, enlace, enlaceTexto);
	}

	private Long idDeReferencia(String referencia, String prefijo) {
		if (referencia == null || !referencia.startsWith(prefijo)) {
			return null;
		}
		try {
			return Long.valueOf(referencia.substring(prefijo.length()));
		} catch (NumberFormatException ex) {
			return null;
		}
	}

	public static class EventoLinea {
		private final String titulo;
		private final String descripcion;
		private final LocalDate fecha;
		private final BigDecimal variacion;
		private final BigDecimal saldo;
		private final String claseChip;
		private final String icono;
		private final String enlace;
		private final String enlaceTexto;

		public EventoLinea(String titulo, String descripcion, LocalDate fecha, BigDecimal variacion,
				BigDecimal saldo, String claseChip, String icono, String enlace, String enlaceTexto) {
			this.titulo = titulo;
			this.descripcion = descripcion;
			this.fecha = fecha;
			this.variacion = variacion;
			this.saldo = saldo;
			this.claseChip = claseChip;
			this.icono = icono;
			this.enlace = enlace;
			this.enlaceTexto = enlaceTexto;
		}

		public String getTitulo() {
			return titulo;
		}

		public String getDescripcion() {
			return descripcion;
		}

		public LocalDate getFecha() {
			return fecha;
		}

		public BigDecimal getVariacion() {
			return variacion;
		}

		public BigDecimal getSaldo() {
			return saldo;
		}

		public String getClaseChip() {
			return claseChip;
		}

		public String getIcono() {
			return icono;
		}

		public String getEnlace() {
			return enlace;
		}

		public String getEnlaceTexto() {
			return enlaceTexto;
		}

		public String getSigno() {
			return variacion.signum() >= 0 ? "+" : "−";
		}
	}

	public static class ConsumoProduccion {
		private final String receta;
		private final String fecha;
		private BigDecimal cantidadConsumida;
		private final BigDecimal unidadesObtenidas;
		private final String enlace;

		public ConsumoProduccion(String receta, String fecha, BigDecimal cantidadConsumida,
				BigDecimal unidadesObtenidas, String enlace) {
			this.receta = receta;
			this.fecha = fecha;
			this.cantidadConsumida = cantidadConsumida;
			this.unidadesObtenidas = unidadesObtenidas;
			this.enlace = enlace;
		}

		public void sumaConsumido(BigDecimal mas) {
			this.cantidadConsumida = this.cantidadConsumida.add(mas);
		}

		public String getReceta() {
			return receta;
		}

		public String getFecha() {
			return fecha;
		}

		public BigDecimal getCantidadConsumida() {
			return cantidadConsumida;
		}

		public BigDecimal getUnidadesObtenidas() {
			return unidadesObtenidas;
		}

		public String getEnlace() {
			return enlace;
		}
	}
}
