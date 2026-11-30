package com.bakerstock.dominio;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "venta")
public class Venta {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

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
	@JoinColumn(name = "cajero_id", nullable = false)
	private Usuario cajero;

	@NotNull
	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.VARCHAR)
	@Column(nullable = false, length = 40)
	private EstadoVenta estado = EstadoVenta.REGISTRADA;

	@NotNull
	@Column(name = "descuento_porcentaje", nullable = false, precision = 5, scale = 2)
	private BigDecimal descuentoPorcentaje = BigDecimal.ZERO;

	@ManyToOne
	@JoinColumn(name = "autorizado_por_id")
	private Usuario autorizadoPor;

	@Column(name = "fecha_autorizacion")
	private java.time.LocalDateTime fechaAutorizacion;

	@Column(name = "motivo_rechazo")
	private String motivoRechazo;

	@NotNull
	@Column(nullable = false, precision = 14, scale = 0)
	private BigDecimal total = BigDecimal.ZERO;

	@Size(min = 1)
	@OneToMany(mappedBy = "venta", cascade = CascadeType.ALL, orphanRemoval = true)
	private List<VentaLinea> lineas = new ArrayList<>();

	public Long getId() {
		return id;
	}

	public LocalDate getFecha() {
		return fecha;
	}

	public void setFecha(LocalDate fecha) {
		this.fecha = fecha;
	}

	public Usuario getCajero() {
		return cajero;
	}

	public void setCajero(Usuario cajero) {
		this.cajero = cajero;
	}

	public EstadoVenta getEstado() {
		return estado;
	}

	public void setEstado(EstadoVenta estado) {
		this.estado = estado;
	}

	public BigDecimal getDescuentoPorcentaje() {
		return descuentoPorcentaje;
	}

	public void setDescuentoPorcentaje(BigDecimal descuentoPorcentaje) {
		this.descuentoPorcentaje = descuentoPorcentaje;
	}

	public BigDecimal getTotal() {
		return total;
	}

	public void setTotal(BigDecimal total) {
		this.total = total;
	}

	public Usuario getAutorizadoPor() {
		return autorizadoPor;
	}

	public void setAutorizadoPor(Usuario autorizadoPor) {
		this.autorizadoPor = autorizadoPor;
	}

	public java.time.LocalDateTime getFechaAutorizacion() {
		return fechaAutorizacion;
	}

	public void setFechaAutorizacion(java.time.LocalDateTime fechaAutorizacion) {
		this.fechaAutorizacion = fechaAutorizacion;
	}

	public String getMotivoRechazo() {
		return motivoRechazo;
	}

	public void setMotivoRechazo(String motivoRechazo) {
		this.motivoRechazo = motivoRechazo;
	}

	public List<VentaLinea> getLineas() {
		return lineas;
	}

	public void setLineas(List<VentaLinea> lineas) {
		this.lineas = lineas;
	}
}