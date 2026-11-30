package no.nav.foreldrepenger.web.server.abac;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import no.nav.foreldrepenger.behandlingslager.behandling.personopplysning.PersonopplysningRepository;
import no.nav.foreldrepenger.behandlingslager.pip.PipRepository;
import no.nav.foreldrepenger.domene.typer.AktørId;
import no.nav.foreldrepenger.domene.typer.Saksnummer;
import no.nav.foreldrepenger.web.app.tjenester.fagsak.dto.SaksnummerDto;
import no.nav.foreldrepenger.web.server.abac.SakOgPersonerDto.RegisterdataStatus;

class PipRestTjenesteTest {

    private PipRepository pipRepository;
    private PersonopplysningRepository personopplysningRepository;
    private PipRestTjeneste pipRestTjeneste;

    @BeforeEach
    void setUp() {
        pipRepository = mock(PipRepository.class);
        personopplysningRepository = mock(PersonopplysningRepository.class);
        pipRestTjeneste = new PipRestTjeneste(pipRepository, personopplysningRepository);
    }

    @Test
    void skalReturnereRegisterdataStatusInnhentetNårNyesteYtelsesbehandlingHarRegisterdata() {
        var saksnummer = new Saksnummer("12345");
        var eier = AktørId.dummy();
        when(pipRepository.hentAktørIdSomEierFagsak(saksnummer)).thenReturn(Optional.of(eier));
        when(personopplysningRepository.hentAktørIdKnyttetTilSaksnummer(saksnummer)).thenReturn(Set.of(eier));
        when(personopplysningRepository.harRegisterInformasjon(saksnummer)).thenReturn(true);

        var dto = pipRestTjeneste.hentFullInfoForSak(new SaksnummerDto("12345"));

        assertThat(dto.saksnummer()).isEqualTo("12345");
        assertThat(dto.saksident()).isEqualTo(eier.getId());
        assertThat(dto.identer()).containsExactly(eier.getId());
        assertThat(dto.registerdataStatus()).isEqualTo(RegisterdataStatus.REGISTERDATA_INNHENTET);
    }

    @Test
    void skalReturnereRegisterdataStatusIkkeInnhentetNårSakIkkeHarRegisterdata() {
        var saksnummer = new Saksnummer("54321");
        var eier = AktørId.dummy();
        when(pipRepository.hentAktørIdSomEierFagsak(saksnummer)).thenReturn(Optional.of(eier));
        when(personopplysningRepository.hentAktørIdKnyttetTilSaksnummer(saksnummer)).thenReturn(Set.of(eier));
        when(personopplysningRepository.harRegisterInformasjon(saksnummer)).thenReturn(false);

        var dto = pipRestTjeneste.hentFullInfoForSak(new SaksnummerDto("54321"));

        assertThat(dto.registerdataStatus()).isEqualTo(RegisterdataStatus.REGISTERDATA_IKKE_INNHENTET);
    }

    @Test
    void skalSetteRegisterdataStatusPerSakVedBulkOppslag() {
        var sakMed = new Saksnummer("100");
        var sakUten = new Saksnummer("200");
        var eier = AktørId.dummy();
        when(pipRepository.hentAktørIdSomEierFagsak(sakMed)).thenReturn(Optional.of(eier));
        when(pipRepository.hentAktørIdSomEierFagsak(sakUten)).thenReturn(Optional.of(eier));
        when(personopplysningRepository.hentAktørIdKnyttetTilSaksnummer(sakMed)).thenReturn(Set.of(eier));
        when(personopplysningRepository.hentAktørIdKnyttetTilSaksnummer(sakUten)).thenReturn(Set.of(eier));
        when(personopplysningRepository.harRegisterInformasjon(sakMed)).thenReturn(true);
        when(personopplysningRepository.harRegisterInformasjon(sakUten)).thenReturn(false);

        var resultat = pipRestTjeneste.hentFullInfoForSakEr(new PipRestTjeneste.SaksnummerSetDto(Set.of(
            new PipRestTjeneste.SaksnummerPlainDto("100"),
            new PipRestTjeneste.SaksnummerPlainDto("200"))));

        assertThat(resultat).anySatisfy(dto -> {
            assertThat(dto.saksnummer()).isEqualTo("100");
            assertThat(dto.registerdataStatus()).isEqualTo(RegisterdataStatus.REGISTERDATA_INNHENTET);
        }).anySatisfy(dto -> {
            assertThat(dto.saksnummer()).isEqualTo("200");
            assertThat(dto.registerdataStatus()).isEqualTo(RegisterdataStatus.REGISTERDATA_IKKE_INNHENTET);
        });
    }
}
