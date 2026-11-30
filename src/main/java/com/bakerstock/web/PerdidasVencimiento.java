package com.bakerstock.web;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import com.bakerstock.repositorio.MovimientoInventarioRepository;

/**
 * Cálculo de solo lectura de las pérdidas por vencimiento del mes actual.
 */
public final class PerdidasVencimiento {

	public static final String MOTIVO_RETIRO = "RETIRO";
	public static final String CAUSA_VENCIMIENTO = "CAUSA:VENCIMIENTO";

	private PerdidasVencimiento() {
	}

	public static Perdida calcular(MovimientoInventarioRepository movimientos,
			LocalDate primerDiaMes, LocalDate primerDiaMesSiguiente) {
		LocalDateTime desde = primerDiaMes.atStartOfDay();
		LocalDateTime hasta = primerDiaMesSiguiente.atStartOfDay();
		Object[] resultado = movimientos.sumPerdidasPorVencimiento(
				MOTIVO_RETIRO, CAUSA_VENCIMIENTO, desde, hasta);
		Object[] fila = resultado.length > 0 && resultado[0] instanceof Object[] filaInterna
				? filaInterna : resultado;
		BigDecimal importe = new BigDecimal(fila[0].toString());
		long lotes = ((Number) fila[1]).longValue();
		return new Perdida(importe, lotes, lotes == 0);
	}

	public static class Perdida {
		private final BigDecimal importe;
		private final long lotes;
		private final boolean sinRetiros;

		public Perdida(BigDecimal importe, long lotes, boolean sinRetiros) {
			this.importe = importe;
			this.lotes = lotes;
			this.sinRetiros = sinRetiros;
		}

		public BigDecimal getImporte() {
			return importe;
		}

		public long getLotes() {
			return lotes;
		}

		public boolean isSinRetiros() {
			return sinRetiros;
		}
	}
}
