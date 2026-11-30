package com.upc.jadesbackend.services;
import com.upc.jadesbackend.dtos.*;
import com.upc.jadesbackend.entities.*;
import com.upc.jadesbackend.repositories.*;
import com.upc.jadesbackend.exceptions.NegocioException;
import com.upc.jadesbackend.security.principal.UsuarioPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.HttpStatus;
import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
@Transactional
public class ClienteService {
    private final ClienteRepositorio repositorio;
    private final AccesoNegocioService acceso;
    private final UsuarioRepositorio usuarios;

    public ResponseClienteDTO registrar(Long tienda, RequestAltaClienteDTO dto, UsuarioPrincipal usuario) {
        Tienda establecimiento = acceso.exigir(tienda, usuario);
        String correo = dto.correoCliente().trim().toLowerCase(Locale.ROOT);
        Usuario cuenta = usuarios.findByCorreoUsuarioIgnoreCase(correo)
                .orElseThrow(() -> new NegocioException(HttpStatus.NOT_FOUND, "El cliente debe crear su cuenta en JADES antes de vincularse"));
        if (!"CLIENTE".equals(cuenta.getRol()) || !Boolean.TRUE.equals(cuenta.getActivo()))
            throw new NegocioException(HttpStatus.CONFLICT, "No es posible vincular esa cuenta");
        String dni = cuenta.getDniUsuario();
        if (dni == null || !dni.matches("[0-9]{8}"))
            throw new NegocioException(HttpStatus.CONFLICT, "La cuenta requiere regularizar su DNI antes de vincularse");
        if (repositorio.findByIdUsuario_IdAndIdTienda_Id(cuenta.getId(), tienda).isPresent())
            throw new NegocioException(HttpStatus.CONFLICT, "La cuenta ya está vinculada a esta tienda");
        Cliente e = new Cliente();
        e.setIdTienda(establecimiento);
        e.setIdUsuario(cuenta);
        e.setEstadoCliente("ACTIVO");
        aplicar(tienda, e, new RequestClienteDTO(cuenta.getNombreUsuario(), dni, cuenta.getTelefonoUsuario()));
        e.setCorreoCliente(cuenta.getCorreoUsuario());
        try {
            return ResponseClienteDTO.de(repositorio.saveAndFlush(e));
        } catch (org.springframework.dao.DataIntegrityViolationException ex) {
            throw new NegocioException(HttpStatus.CONFLICT, "Ya existe un cliente con esa cuenta o DNI en la tienda");
        }
    }
    public ResponseClienteDTO actualizar(Long tienda, Long id, RequestClienteDTO dto, UsuarioPrincipal usuario) {
        acceso.exigir(tienda, usuario);
        Cliente e = repositorio.bloquearPorIdYTienda(id, tienda)
                .orElseThrow(() -> new NegocioException(HttpStatus.NOT_FOUND, "Cliente no encontrado en esta tienda"));
        if (e.getIdUsuario() != null && !e.getDniCliente().equals(dto.dniCliente()))
            throw new NegocioException(HttpStatus.CONFLICT, "No se puede modificar el DNI de una cuenta vinculada");
        aplicar(tienda, e, dto);
        return ResponseClienteDTO.de(repositorio.save(e));
    }
    public ResponseClienteDTO desactivar(Long tienda, Long id, UsuarioPrincipal usuario) {
        acceso.exigir(tienda, usuario);
        Cliente e = repositorio.bloquearPorIdYTienda(id, tienda)
                .orElseThrow(() -> new NegocioException(HttpStatus.NOT_FOUND, "Cliente no encontrado en esta tienda"));
        e.setEstadoCliente("INACTIVO");
        return ResponseClienteDTO.de(repositorio.save(e));
    }
    public ResponseClienteDTO reactivar(Long tienda, Long id, UsuarioPrincipal usuario) {
        acceso.exigir(tienda, usuario);
        Cliente e = repositorio.bloquearPorIdYTienda(id, tienda)
                .orElseThrow(() -> new NegocioException(HttpStatus.NOT_FOUND, "Cliente no encontrado en esta tienda"));
        e.setEstadoCliente("ACTIVO");
        return ResponseClienteDTO.de(repositorio.save(e));
    }
    @Transactional(readOnly=true)
    public List<ResponseClienteDTO> listar(Long tienda, boolean soloActivos, UsuarioPrincipal usuario) {
        acceso.exigirParaConsulta(tienda, usuario);
        return (soloActivos ? repositorio.findByIdTienda_IdAndEstadoClienteOrderByIdAsc(tienda, "ACTIVO") : repositorio.findByIdTienda_IdOrderByIdAsc(tienda))
                .stream().map(ResponseClienteDTO::de).toList();
    }
    @Transactional(readOnly=true)
    public ResponseClienteDTO consultar(Long tienda, Long id, UsuarioPrincipal usuario) {
        acceso.exigirParaConsulta(tienda, usuario);
        return ResponseClienteDTO.de(buscar(tienda, id));
    }
    @Transactional(readOnly = true)
    public Cliente consultarFichaPropia(Long idUsuario, Long idTienda) {
        if (idTienda != null) {
            return repositorio.findByIdUsuario_IdAndIdTienda_Id(idUsuario, idTienda)
                    .orElseThrow(() -> new NegocioException(HttpStatus.NOT_FOUND, "No tienes una cuenta en esta tienda"));
        }
        List<Cliente> fichas = repositorio.findAllByIdUsuario_IdOrderByIdAsc(idUsuario);
        if (fichas.isEmpty())
            throw new NegocioException(HttpStatus.NOT_FOUND, "No existe un cliente vinculado al usuario autenticado");
        if (fichas.size() > 1)
            throw new NegocioException(HttpStatus.BAD_REQUEST, "Selecciona la tienda que deseas consultar");
        return fichas.get(0);
    }

    private Cliente buscar(Long tienda, Long id) {
        return repositorio.findByIdAndIdTienda_Id(id, tienda).orElseThrow(() -> new NegocioException(HttpStatus.NOT_FOUND, "Cliente no encontrado en esta tienda"));
    }
    private void aplicar(Long tienda, Cliente e, RequestClienteDTO dto) {
        if (repositorio.existsByIdTienda_IdAndDniClienteAndIdNot(tienda, dto.dniCliente(), e.getId() == null ? -1L : e.getId()))
            throw new NegocioException(HttpStatus.CONFLICT, "Ya existe un cliente con este DNI en la tienda");
        e.setNombreCliente(dto.nombreCliente());
        e.setDniCliente(dto.dniCliente());
        e.setTelefonoCliente(dto.telefonoCliente());

    }
}