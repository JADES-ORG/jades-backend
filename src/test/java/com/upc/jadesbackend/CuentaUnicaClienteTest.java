package com.upc.jadesbackend;

import com.upc.jadesbackend.dtos.RequestAltaClienteDTO;
import com.upc.jadesbackend.entities.Cliente;
import com.upc.jadesbackend.entities.Tienda;
import com.upc.jadesbackend.entities.Usuario;
import com.upc.jadesbackend.exceptions.NegocioException;
import com.upc.jadesbackend.repositories.ClienteRepositorio;
import com.upc.jadesbackend.repositories.UsuarioRepositorio;
import com.upc.jadesbackend.security.dtos.RequestRegistroClienteDTO;
import com.upc.jadesbackend.security.principal.UsuarioPrincipal;
import com.upc.jadesbackend.security.services.RegistroClienteService;
import com.upc.jadesbackend.services.AccesoNegocioService;
import com.upc.jadesbackend.services.ClienteService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CuentaUnicaClienteTest {
    private final UsuarioRepositorio usuarios = mock(UsuarioRepositorio.class);
    private final ClienteRepositorio clientes = mock(ClienteRepositorio.class);
    private final AccesoNegocioService acceso = mock(AccesoNegocioService.class);
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
    private final RegistroClienteService registro = new RegistroClienteService(usuarios, clientes, encoder);
    private final ClienteService servicio = new ClienteService(clientes, acceso, usuarios);

    private RequestRegistroClienteDTO solicitud() {
        return new RequestRegistroClienteDTO("María Prueba", "99001001", null, "Maria@ejemplo.test", "ClaveDemo123");
    }

    @Test
    void autorregistroCreaSoloUsuarioClienteConPasswordCifrado() {
        registro.registrar(solicitud());
        var captor = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarios).saveAndFlush(captor.capture());
        Usuario u = captor.getValue();
        assertEquals("CLIENTE", u.getRol());
        assertEquals("99001001", u.getDniUsuario());
        assertEquals("maria@ejemplo.test", u.getCorreoUsuario());
        assertTrue(encoder.matches("ClaveDemo123", u.getPasswordHash()));
        verify(clientes, never()).saveAndFlush(any());
    }

    @Test
    void rechazaDniDuplicadoInclusoConOtroCorreo() {
        when(usuarios.existsByDniUsuario("99001001")).thenReturn(true);
        assertEquals(HttpStatus.CONFLICT, assertThrows(NegocioException.class, () -> registro.registrar(solicitud())).getEstado());
        verify(usuarios, never()).saveAndFlush(any());
    }

    @Test
    void rechazaDniHistoricoSinMigrar() {
        when(clientes.existsByDniCliente("99001001")).thenReturn(true);
        assertEquals(HttpStatus.CONFLICT, assertThrows(NegocioException.class, () -> registro.registrar(solicitud())).getEstado());
    }

    @Test
    void rechazaColisionEnBaseDeDatos() {
        when(usuarios.saveAndFlush(any(Usuario.class))).thenThrow(new DataIntegrityViolationException("duplicado"));
        assertEquals(HttpStatus.CONFLICT, assertThrows(NegocioException.class, () -> registro.registrar(solicitud())).getEstado());
    }

    @Test
    void vinculaMismaCuentaEnDosTiendasSinCrearOtroUsuario() {
        Usuario u = new Usuario();
        u.setId(10L);
        u.setRol("CLIENTE");
        u.setActivo(true);
        u.setDniUsuario("99001001");
        u.setNombreUsuario("María Prueba");
        u.setCorreoUsuario("maria@ejemplo.test");
        UsuarioPrincipal admin = mock(UsuarioPrincipal.class);
        Tienda a = new Tienda();
        a.setId(1L);
        Tienda b = new Tienda();
        b.setId(2L);
        when(acceso.exigir(1L, admin)).thenReturn(a);
        when(acceso.exigir(2L, admin)).thenReturn(b);
        when(usuarios.findByCorreoUsuarioIgnoreCase("maria@ejemplo.test")).thenReturn(Optional.of(u));
        when(clientes.saveAndFlush(any(Cliente.class))).thenAnswer(inv -> inv.getArgument(0));
        var dto = new RequestAltaClienteDTO("maria@ejemplo.test");
        servicio.registrar(1L, dto, admin);
        servicio.registrar(2L, dto, admin);
        var captor = ArgumentCaptor.forClass(Cliente.class);
        verify(clientes, times(2)).saveAndFlush(captor.capture());
        assertEquals(1L, captor.getAllValues().get(0).getIdTienda().getId());
        assertEquals(2L, captor.getAllValues().get(1).getIdTienda().getId());
        assertTrue(captor.getAllValues().stream().allMatch(c -> c.getIdUsuario() == u && "99001001".equals(c.getDniCliente())));
        verify(usuarios, never()).saveAndFlush(any());
        when(clientes.findByIdUsuario_IdAndIdTienda_Id(10L, 1L)).thenReturn(Optional.of(captor.getAllValues().get(0)));
        assertEquals(HttpStatus.CONFLICT, assertThrows(NegocioException.class, () -> servicio.registrar(1L, dto, admin)).getEstado());
    }
}
