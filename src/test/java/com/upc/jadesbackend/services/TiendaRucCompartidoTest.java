package com.upc.jadesbackend.services;

import com.upc.jadesbackend.dtos.RequestRegistrarTiendaDTO;
import com.upc.jadesbackend.dtos.RequestActualizarTiendaDTO;
import com.upc.jadesbackend.entities.Tienda;
import com.upc.jadesbackend.entities.Usuario;
import com.upc.jadesbackend.repositories.AuditoriaRepositorio;
import com.upc.jadesbackend.repositories.TiendaRepositorio;
import com.upc.jadesbackend.repositories.UsuarioRepositorio;
import com.upc.jadesbackend.repositories.UsuarioTiendaRepositorio;
import com.upc.jadesbackend.security.principal.UsuarioPrincipal;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.times;

class TiendaRucCompartidoTest {
    private final TiendaRepositorio tiendas = mock(TiendaRepositorio.class);
    private final UsuarioRepositorio usuarios = mock(UsuarioRepositorio.class);
    private final UsuarioTiendaRepositorio vinculos = mock(UsuarioTiendaRepositorio.class);
    private final AuditoriaRepositorio auditorias = mock(AuditoriaRepositorio.class);
    private final TiendaService servicio = new TiendaService(tiendas, usuarios, vinculos, auditorias,
            mock(PasswordEncoder.class));

    private Usuario usuario(Long id, String rol) {
        Usuario usuario = new Usuario();
        usuario.setId(id);
        usuario.setRol(rol);
        usuario.setActivo(true);
        usuario.setCorreoUsuario("usuario" + id + "@example.com");
        return usuario;
    }

    @Test
    void registraDosEstablecimientosConElMismoRuc() {
        Usuario admin = usuario(2L, "ADMIN_NEGOCIO");
        when(usuarios.findById(2L)).thenReturn(Optional.of(admin));
        when(usuarios.findById(1L)).thenReturn(Optional.of(usuario(1L, "ADMIN_SISTEMA")));
        AtomicLong ids = new AtomicLong();
        when(tiendas.saveAndFlush(any(Tienda.class))).thenAnswer(invocacion -> {
            Tienda tienda = invocacion.getArgument(0);
            tienda.setId(ids.incrementAndGet());
            return tienda;
        });
        var primera = servicio.registrar(new RequestRegistrarTiendaDTO("Bodega A", "Titular",
                "20990000001", "Bodega", "Dirección A", null, null, null, 2L), 1L);
        var segunda = servicio.registrar(new RequestRegistrarTiendaDTO("Bodega B", "Titular",
                "20990000001", "Bodega", "Dirección B", null, null, null, 2L), 1L);
        assertEquals(primera.documentoTienda(), segunda.documentoTienda());
        assertNotEquals(primera.idTienda(), segunda.idTienda());
        verify(vinculos, times(2)).save(any());
    }

    @Test
    void actualizaRucSinCambiarIdentidadDeTienda() {
        Usuario admin = usuario(1L, "ADMIN_SISTEMA");
        Tienda tienda = new Tienda();
        tienda.setId(2L);
        tienda.setEstadoTienda("ACTIVO");
        tienda.setDocumentoTienda("20990000002");
        when(tiendas.bloquearParaBaja(2L)).thenReturn(Optional.of(tienda));
        when(usuarios.findById(1L)).thenReturn(Optional.of(admin));
        when(vinculos.listarAdministradores(List.of(2L))).thenReturn(List.of());
        var respuesta = servicio.actualizar(2L, new RequestActualizarTiendaDTO("Bodega B", "Titular",
                "20990000001", "Bodega", "Dirección B", null, null), new UsuarioPrincipal(admin));
        assertEquals(2L, respuesta.idTienda());
        assertEquals("20990000001", respuesta.documentoTienda());
        verify(tiendas).saveAndFlush(tienda);
    }
}
