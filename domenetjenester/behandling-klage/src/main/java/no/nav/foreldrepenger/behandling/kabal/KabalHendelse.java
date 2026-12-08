package no.nav.foreldrepenger.behandling.kabal;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public record KabalHendelse(UUID eventId,
                            String kildeReferanse,
                            String kilde,
                            String kabalReferanse,
                            BehandlingEventType type,
                            BehandlingDetaljer detaljer) {

    public enum BehandlingEventType {
        KLAGEBEHANDLING_AVSLUTTET,
        ANKEBEHANDLING_AVSLUTTET,
        BEHANDLING_FEILREGISTRERT,
        BEHANDLING_ETTER_TRYGDERETTEN_OPPHEVET_AVSLUTTET,
        OMGJOERINGSKRAVBEHANDLING_AVSLUTTET,
        GJENOPPTAKSBEHANDLING_AVSLUTTET
    }

    public record BehandlingDetaljer(AvsluttetDetaljer klagebehandlingAvsluttet,
                                     AvsluttetDetaljer ankebehandlingAvsluttet,
                                     BehandlingFeilregistrertDetaljer behandlingFeilregistrert,
                                     AvsluttetDetaljer behandlingEtterTrygderettenOpphevetAvsluttet,
                                     AvsluttetDetaljer omgjoeringskravbehandlingAvsluttet,
                                     AvsluttetDetaljer gjenopptaksbehandlingAvsluttet) {}

    public record AvsluttetDetaljer(LocalDateTime avsluttet, KabalUtfall utfall, List<String> journalpostReferanser) {}

    public record BehandlingFeilregistrertDetaljer(LocalDateTime feilregistrert, BehandlingType type, String navIdent, String reason) {}

    public enum BehandlingType {
        KLAGE, ANKE, ANKE_I_TRYGDERETTEN, BEHANDLING_ETTER_TRYGDERETTEN_OPPHEVET,
        OMGJOERINGSKRAV, BEGJAERING_OM_GJENOPPTAK, BEGJAERING_OM_GJENOPPTAK_I_TRYGDERETTEN
    }
}


