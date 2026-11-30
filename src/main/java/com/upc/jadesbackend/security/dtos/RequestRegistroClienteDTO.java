package com.upc.jadesbackend.security.dtos;

import jakarta.validation.constraints.*;

public record RequestRegistroClienteDTO(
        @NotBlank @Size(max = 200) String nombre,
        @NotBlank @Pattern(regexp = "[0-9]{8}") String dni,
        @Size(max = 15) @Pattern(regexp = "[+0-9() -]*") String telefono,
        @NotBlank @Email @Size(max = 150) String correo,
        @NotBlank @Size(min = 8, max = 72) String contrasena
) {}
