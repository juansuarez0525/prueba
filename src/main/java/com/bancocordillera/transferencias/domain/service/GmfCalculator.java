package com.bancocordillera.transferencias.domain.service;

import java.math.BigDecimal;
import java.math.RoundingMode;

public class GmfCalculator {

    public static final long LIMITE_EXENCION_MENSUAL = 17_500_000L;
    private static final BigDecimal TARIFA = new BigDecimal("0.004");

    public long calcular(long valorTransferencia, boolean exentaGmf, long acumuladoDebitosMensual) {
        if (valorTransferencia <= 0) {
            return 0L;
        }
        long baseGravable = valorTransferencia;
        if (exentaGmf) {
            long remanenteExento = Math.max(LIMITE_EXENCION_MENSUAL - acumuladoDebitosMensual, 0L);
            baseGravable = Math.max(valorTransferencia - remanenteExento, 0L);
        }
        BigDecimal gmf = BigDecimal.valueOf(baseGravable).multiply(TARIFA);
        return gmf.setScale(0, RoundingMode.HALF_UP).longValue();
    }
}
