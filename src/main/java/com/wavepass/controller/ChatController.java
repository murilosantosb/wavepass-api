package com.wavepass.controller;

import com.wavepass.dto.ChatEntradaDTO;
import com.wavepass.dto.ChatRespostaDTO;
import com.wavepass.model.Usuario;
import com.wavepass.service.ChatService;
import jakarta.validation.Valid;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import com.wavepass.dto.ErroRespostaDTO;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/wavepass/chat")
public class ChatController {

    private final ChatService chatService;

    public ChatController(ChatService chatService) {
        this.chatService = chatService;
    }

    @PostMapping("/mensagens")
    @Operation(responses = {
            @ApiResponse(responseCode = "200", description = "Resposta do assistente",
                    content = @Content(schema = @Schema(implementation = ChatRespostaDTO.class))),
            @ApiResponse(responseCode = "429", description = "Limite de uso do provedor atingido. Respeite o intervalo informado antes de reenviar.",
                    headers = @Header(name = "Retry-After", description = "Tempo de espera em segundos",
                            schema = @Schema(type = "integer", format = "int64")),
                    content = @Content(schema = @Schema(implementation = ErroRespostaDTO.class)))
    })
    public ResponseEntity<ChatRespostaDTO> responderPergunta(@RequestBody @Valid ChatEntradaDTO entrada,
                                                              @AuthenticationPrincipal Usuario usuario) {
        return ResponseEntity.ok(chatService.responderPergunta(entrada, usuario));
    }
}
