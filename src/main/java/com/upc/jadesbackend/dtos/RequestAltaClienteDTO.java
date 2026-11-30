package com.upc.jadesbackend.dtos;

import jakarta.validation.constraints.*;

public record RequestAltaClienteDTO(
        @NotBlank @Email @Size(max = 150) String correoCliente
) {}
