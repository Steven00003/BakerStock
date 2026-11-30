package com.bakerstock.repositorio;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.bakerstock.dominio.ConteoFisico;

public interface ConteoFisicoRepository extends JpaRepository<ConteoFisico, Long> {

	@EntityGraph(attributePaths = {"insumo", "usuario"})
	List<ConteoFisico> findAllByOrderByFechaDescIdDesc();

	@Query("select c from ConteoFisico c "
			+ "where (:insumoId is null or c.insumo.id = :insumoId) "
			+ "and (:desde is null or c.fecha >= :desde) "
			+ "and (:hasta is null or c.fecha <= :hasta) "
			+ "and (:tipo is null or :tipo = '' "
			+ "or (:tipo = 'FALTANTE' and c.diferencia < 0) "
			+ "or (:tipo = 'SOBRANTE' and c.diferencia > 0) "
			+ "or (:tipo = 'SIN_DIFERENCIA' and c.diferencia = 0)) "
			+ "order by c.fecha desc, c.id desc")
	Page<ConteoFisico> buscar(@Param("insumoId") Long insumoId,
			@Param("desde") java.time.LocalDate desde,
			@Param("hasta") java.time.LocalDate hasta,
			@Param("tipo") String tipo, Pageable pageable);

	@EntityGraph(attributePaths = {"insumo", "usuario"})
	java.util.Optional<ConteoFisico> findWithDetallesById(Long id);

	long countByFechaBetween(java.time.LocalDate desde, java.time.LocalDate hasta);
}
