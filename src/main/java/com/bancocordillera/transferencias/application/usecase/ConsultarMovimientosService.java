package com.bancocordillera.transferencias.application.usecase;

import com.bancocordillera.transferencias.application.port.in.ConsultarMovimientosUseCase;
import com.bancocordillera.transferencias.application.port.out.CuentaPort;
import com.bancocordillera.transferencias.application.port.out.MovimientoPort;
import com.bancocordillera.transferencias.application.usecase.result.MovimientoPaginaResultado;
import com.bancocordillera.transferencias.domain.exception.BusinessErrorCode;
import com.bancocordillera.transferencias.domain.exception.BusinessException;
import java.time.OffsetDateTime;
import java.time.YearMonth;
import java.time.ZoneOffset;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

@Service
public class ConsultarMovimientosService implements ConsultarMovimientosUseCase {

    private final CuentaPort cuentaPort;
    private final MovimientoPort movimientoPort;

    public ConsultarMovimientosService(CuentaPort cuentaPort, MovimientoPort movimientoPort) {
        this.cuentaPort = cuentaPort;
        this.movimientoPort = movimientoPort;
    }

    @Override
    public Mono<MovimientoPaginaResultado> consultar(String cuenta, YearMonth periodo, int pagina, int tamano, String documentoSolicitante) {
        int paginaNormalizada = Math.max(pagina, 1);
        int tamanoNormalizado = Math.min(Math.max(tamano, 1), 100);
        int offset = (paginaNormalizada - 1) * tamanoNormalizado;
        OffsetDateTime inicio = periodo.atDay(1).atStartOfDay().atOffset(ZoneOffset.UTC);
        OffsetDateTime fin = periodo.plusMonths(1).atDay(1).atStartOfDay().atOffset(ZoneOffset.UTC);
        return cuentaPort.buscarPorNumero(cuenta)
            .switchIfEmpty(Mono.error(new BusinessException(BusinessErrorCode.CUENTA_NO_EXISTE, "La cuenta no existe")))
            .flatMap(c -> c.documentoTitular().equals(documentoSolicitante)
                ? Mono.just(c)
                : Mono.error(new BusinessException(BusinessErrorCode.OPERACION_NO_AUTORIZADA, "No autorizado"))
            )
            .then(Mono.zip(
                movimientoPort.listarPorCuentaYPeriodo(cuenta, inicio, fin, offset, tamanoNormalizado),
                movimientoPort.contarPorCuentaYPeriodo(cuenta, inicio, fin)
            ))
            .map(tuple -> new MovimientoPaginaResultado(tuple.getT1(), paginaNormalizada, tamanoNormalizado, tuple.getT2()));
    }
}
