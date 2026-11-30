package com.bakerstock.repositorio;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.bakerstock.dominio.Insumo;
import com.bakerstock.dominio.MovimientoInventario;
import com.bakerstock.dominio.TipoMovimiento;

public interface MovimientoInventarioRepository extends JpaRepository<MovimientoInventario, Long> {

	List<MovimientoInventario> findByInsumoOrderByFechaDesc(Insumo insumo);

	List<MovimientoInventario> findByInsumoOrderByFechaAscIdAsc(Insumo insumo);

	List<MovimientoInventario> findByReferenciaOrderByFechaAscIdAsc(String referencia);

	/**
	 * Consumo por insumo en la ventana de cobertura: una sola fila por insumo
	 * con la suma de salidas por producción, sin recorrer movimientos en memoria.
	 */
	@Query("""
			select m.insumo.id, sum(m.cantidad)
			from MovimientoInventario m
			where m.tipo = :tipo
			  and m.motivo = :motivo
			  and m.fecha >= :desde
			  and m.fecha < :hasta
			group by m.insumo.id
			""")
	List<Object[]> sumConsumoProduccionPorInsumo(
			@Param("tipo") TipoMovimiento tipo,
			@Param("motivo") String motivo,
			@Param("desde") LocalDateTime desde,
			@Param("hasta") LocalDateTime hasta);

	/**
	 * Pérdidas del mes: importe agregado y cantidad de lotes distintos
	 * retirados por vencimiento.
	 */
	@Query("""
			select coalesce(sum(m.cantidad * l.costoUnitario), 0), count(distinct m.lote.id)
			from MovimientoInventario m
			join m.lote l
			where m.motivo = :motivo
			  and m.referencia = :referencia
			  and m.fecha >= :desde
			  and m.fecha < :hasta
			""")
	Object[] sumPerdidasPorVencimiento(
			@Param("motivo") String motivo,
			@Param("referencia") String referencia,
			@Param("desde") LocalDateTime desde,
			@Param("hasta") LocalDateTime hasta);
}
