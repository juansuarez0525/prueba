package com.bancocordillera.transferencias.application.usecase;

import com.bancocordillera.transferencias.application.port.in.ConsultarTransferenciaUseCase;
import com.bancocordillera.transferencias.application.port.out.CuentaPort;
import com.bancocordillera.transferencias.application.port.out.TransferenciaPort;
import com.bancocordillera.transferencias.application.usecase.result.TransferenciaResultado;
import com.bancocordillera.transferencias.domain.exception.BusinessErrorCode;
import com.bancocordillera.transferencias.domain.exception.BusinessException;
import com.bancocordillera.transferencias.domain.model.Transferencia;
import com.bancocordillera.transferencias.domain.model.TransferenciaEstado;
import java.util.UUID;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

@Service
public class ConsultarTransferenciaService implements ConsultarTransferenciaUseCase {

    private final TransferenciaPort transferenciaPort;
    private final CuentaPort cuentaPort;

    public ConsultarTransferenciaService(TransferenciaPort transferenciaPort, CuentaPort cuentaPort) {
        this.transferenciaPort = transferenciaPort;
        this.cuentaPort = cuentaPort;
    }

    @Override
    public Mono<TransferenciaResultado> consultar(UUID transferenciaId, String documentoSolicitante) {
        return transferenciaPort.buscarPorId(transferenciaId)
            .switchIfEmpty(Mono.error(new BusinessException(BusinessErrorCode.TRANSFERENCIA_NO_EXISTE, "Transferencia no encontrada")))
            .flatMap(transferencia -> autorizar(transferencia, documentoSolicitante).thenReturn(transferencia))
            .map(this::mapear);
    }

    private Mono<Void> autorizar(Transferencia transferencia, String documentoSolicitante) {
        return cuentaPort.buscarPorNumero(transferencia.cuentaOrigen())
            .switchIfEmpty(Mono.error(new BusinessException(BusinessErrorCode.OPERACION_NO_AUTORIZADA, "No autorizado")))
            .flatMap(cuenta -> cuenta.documentoTitular().equals(documentoSolicitante)
                ? Mono.empty()
                : Mono.error(new BusinessException(BusinessErrorCode.OPERACION_NO_AUTORIZADA, "No autorizado"))
            );
    }

    private TransferenciaResultado mapear(Transferencia transferencia) {
        int status = transferencia.estado() == TransferenciaEstado.EN_PROCESO ? 202 : 200;
        return new TransferenciaResultado(
            transferencia.id(),
            transferencia.estado(),
            transferencia.valor(),
            transferencia.gmf(),
            transferencia.fecha(),
            enmascarar(transferencia.cuentaOrigen()),
            enmascarar(transferencia.cuentaDestino()),
            status
        );
    }

    private String enmascarar(String cuenta) {
        if (cuenta == null || cuenta.length() <= 4) {
            return "****" + cuenta;
        }
        return "****" + cuenta.substring(cuenta.length() - 4);
    }
}
