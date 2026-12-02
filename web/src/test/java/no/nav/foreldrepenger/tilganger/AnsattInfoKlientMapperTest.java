package no.nav.foreldrepenger.tilganger;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.LinkedHashSet;
import java.util.Set;

import org.junit.jupiter.api.Test;

import no.nav.vedtak.sikkerhet.kontekst.AnsattGruppe;


class AnsattInfoKlientMapperTest {

    @Test
    void skalMappeSaksbehandlerGruppeTilKanSaksbehandleRettighet() {
        var brukerUtenforSaksbehandlerGruppe = getTestBruker(false, true, false, false);
        var brukerISaksbehandlerGruppe = getTestSaksbehandler(false);

        var innloggetBrukerUtenSaksbehandlerRettighet = AnsattInfoKlient.mapTilDomene(standard(), brukerUtenforSaksbehandlerGruppe);
        var innloggetBrukerMedSaksbehandlerRettighet = AnsattInfoKlient.mapTilDomene(standard(), brukerISaksbehandlerGruppe);

        assertThat(innloggetBrukerUtenSaksbehandlerRettighet.kanSaksbehandle()).isFalse();
        assertThat(innloggetBrukerMedSaksbehandlerRettighet.kanSaksbehandle()).isTrue();
    }

    @Test
    void skalMappeVeilederGruppeTilKanVeiledeRettighet() {
        var brukerUtenforVeilederGruppe = getTestBruker(false, false, false, false);
        var brukerIVeilederGruppe = getTestBruker(false, true, false, false);

        var innloggetBrukerUtenVeilederRettighet = AnsattInfoKlient.mapTilDomene(standard(), brukerUtenforVeilederGruppe);
        var innloggetBrukerMedVeilederRettighet = AnsattInfoKlient.mapTilDomene(standard(), brukerIVeilederGruppe);

        assertThat(innloggetBrukerUtenVeilederRettighet.kanVeilede()).isFalse();
        assertThat(innloggetBrukerMedVeilederRettighet.kanVeilede()).isTrue();
    }

    @Test
    void skalMappeOverstyrerGruppeTilKanOverstyreRettighet() {
        var brukerUtenforOverstyrerGruppe = getTestSaksbehandler(false);
        var brukerIOverstyrerGruppe = getTestSaksbehandler(true);

        var innloggetBrukerUtenOverstyrerRettighet = AnsattInfoKlient.mapTilDomene(standard(), brukerUtenforOverstyrerGruppe);
        var innloggetBrukerMedOverstyrerRettighet = AnsattInfoKlient.mapTilDomene(standard(), brukerIOverstyrerGruppe);

        assertThat(innloggetBrukerUtenOverstyrerRettighet.kanOverstyre()).isFalse();
        assertThat(innloggetBrukerMedOverstyrerRettighet.kanOverstyre()).isTrue();
    }

    private static Set<AnsattGruppe> getTestSaksbehandler(boolean kanOverstyre) {
        return getTestBruker(true, true, kanOverstyre, false);
    }

    private static Set<AnsattGruppe> getTestBruker(boolean kanSaksbehandle, boolean kanveilede, boolean kanOverstyre,
                                                    boolean kanOppgavestyre) {
        Set<AnsattGruppe> grupper = new LinkedHashSet<>();
        if (kanSaksbehandle) grupper.add(AnsattGruppe.SAKSBEHANDLER);
        if (kanveilede) grupper.add(AnsattGruppe.VEILEDER);
        if (kanOverstyre) grupper.add(AnsattGruppe.OVERSTYRER);
        if (kanOppgavestyre) grupper.add(AnsattGruppe.OPPGAVESTYRER);
        return grupper;
    }

    private static InnloggetNavAnsatt standard() {
        return new InnloggetNavAnsatt("T123456", "Test Bruker");
    }

}
