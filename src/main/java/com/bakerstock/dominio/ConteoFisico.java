package com.bakerstock.dominio;

import java.math.BigDecimal;
import java.time.LocalDate;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotNull;

@Entity
@Table(name = "conteo_fisico")
public class ConteoFisico {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@NotNull
	@ManyToOne(optional = false)
	@JoinColumn(name = "insumo_id", nullable = false)
	private Insumo insumo;

	@NotNull
	@Column(name = "cantidad_sistema", nullable = false, precision = 14, scale = 3)
	private BigDecimal cantidadSistema;

	@NotNull
	@Column(name = "cantidad_contada", nullable = false, precision = 14, scale = 3)
	private BigDecimal cantidadContada;

	@NotNull
	@Column(nullable = false, precision = 14, scale = 3)
	private BigDecimal diferencia;

	@Column
	private String causa;

	@NotNull
	@Column(nullable = false)
	private LocalDate fecha;

	@PrePersist
	void asignarFecha() {
		if (fecha == null) {
			fecha = LocalDate.now(java.time.ZoneId.of("America/Bogota"));
		}
	}

	@NotNull
	@ManyToOne(optional = false)
	@JoinColumn(name = "usuario_id", nullable = false)
	private Usuario usuario;

	public Long getId() {
		return id;
	}

	public Insumo getInsumo() {
		return insumo;
	}

	public void setInsumo(Insumo insumo) {
		this.insumo = insumo;
	}

	public BigDecimal getCantidadSistema() {
		return cantidadSistema;
	}

	public void setCantidadSistema(BigDecimal cantidadSistema) {
		this.cantidadSistema = cantidadSistema;
	}

	public BigDecimal getCantidadContada() {
		return cantidadContada;
	}

	public void setCantidadContada(BigDecimal cantidadContada) {
		this.cantidadContada = cantidadContada;
	}

	public BigDecimal getDiferencia() {
		return diferencia;
	}

	public void setDiferencia(BigDecimal diferencia) {
		this.diferencia = diferencia;
	}

	public String getCausa() {
		return causa;
	}

	public void setCausa(String causa) {
		this.causa = causa;
	}

	public LocalDate getFecha() {
		return fecha;
	}

	public void setFecha(LocalDate fecha) {
		this.fecha = fecha;
	}

	public Usuario getUsuario() {
		return usuario;
	}

	public void setUsuario(Usuario usuario) {
		this.usuario = usuario;
	}
}