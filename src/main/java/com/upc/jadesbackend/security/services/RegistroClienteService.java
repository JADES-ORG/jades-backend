package com.upc.jadesbackend.security.services;

import com.upc.jadesbackend.entities.Usuario;
import com.upc.jadesbackend.exceptions.NegocioException;
import com.upc.jadesbackend.repositories.ClienteRepositorio;
import com.upc.jadesbackend.repositories.UsuarioRepositorio;
import com.upc.jadesbackend.security.dtos.RequestRegistroClienteDTO;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class RegistroClienteService {
    private final UsuarioRepositorio usuarios;
    private final ClienteRepositorio clientes;
    private final PasswordEncoder encoder;

    @Transactional
    public void registrar(RequestRegistroClienteDTO dto) {
        String correo = dto.correo().trim().toLowerCase(Locale.ROOT);
        String dni = dto.dni();
        if (dto.contrasena().getBytes(StandardCharsets.UTF_8).length > 72)
            throw new NegocioException(HttpStatus.BAD_REQUEST, "La contraseña no puede superar 72 bytes");
        if (usuarios.existsByCorreoUsuarioIgnoreCase(correo)
                || usuarios.existsByDniUsuario(dni)
                || clientes.existsByDniCliente(dni))
            throw new NegocioException(HttpStatus.CONFLICT, "Ya existe una cuenta o ficha con estos datos. Si tienes una cuenta, inicia sesión o recupera tu acceso");
        Usuario usuario = new Usuario();
        usuario.setRol("CLIENTE");
        usuario.setActivo(true);
        usuario.setNombreUsuario(dto.nombre().trim());
        usuario.setDniUsuario(dni);
        usuario.setCorreoUsuario(correo);
        usuario.setTelefonoUsuario(dto.telefono() == null || dto.telefono().isBlank() ? null : dto.telefono().trim());
        usuario.setPasswordHash(encoder.encode(dto.contrasena()));
        try {
            usuarios.saveAndFlush(usuario);
        } catch (DataIntegrityViolationException ex) {
            throw new NegocioException(HttpStatus.CONFLICT, "Ya existe una cuenta con estos datos");
        }
    }
}
