package no.nav.foreldrepenger.behandling.kabal;

import static no.nav.foreldrepenger.behandlingslager.behandling.historikk.HistorikkinnslagLinjeBuilder.fraTilEquals;

import java.util.List;
import java.util.Optional;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import no.nav.foreldrepenger.behandling.klage.KlageVurderingTjeneste;
import no.nav.foreldrepenger.behandlingslager.behandling.Behandling;
import no.nav.foreldrepenger.behandlingslager.behandling.BehandlingType;
import no.nav.foreldrepenger.behandlingslager.behandling.historikk.HistorikkAktør;
import no.nav.foreldrepenger.behandlingslager.behandling.historikk.Historikkinnslag;
import no.nav.foreldrepenger.behandlingslager.behandling.historikk.HistorikkinnslagRepository;
import no.nav.foreldrepenger.behandlingslager.behandling.klage.KlageHjemmel;
import no.nav.foreldrepenger.behandlingslager.behandling.klage.KlageResultatEntitet;
import no.nav.foreldrepenger.behandlingslager.behandling.klage.KlageVurdering;
import no.nav.foreldrepenger.behandlingslager.behandling.klage.KlageVurderingOmgjør;
import no.nav.foreldrepenger.behandlingslager.behandling.klage.KlageVurdertAv;
import no.nav.foreldrepenger.behandlingslager.behandling.repository.BehandlingLås;
import no.nav.foreldrepenger.behandlingslager.behandling.repository.BehandlingRepository;
import no.nav.foreldrepenger.behandlingslager.behandling.verge.VergeAggregat;
import no.nav.foreldrepenger.behandlingslager.behandling.verge.VergeEntitet;
import no.nav.foreldrepenger.behandlingslager.behandling.verge.VergeRepository;
import no.nav.foreldrepenger.behandlingslager.fagsak.Fagsak;
import no.nav.foreldrepenger.domene.person.PersoninfoAdapter;
import no.nav.foreldrepenger.domene.typer.AktørId;
import no.nav.foreldrepenger.domene.typer.JournalpostId;
import no.nav.foreldrepenger.domene.typer.PersonIdent;
import no.nav.foreldrepenger.produksjonsstyring.behandlingenhet.BehandlendeEnhetTjeneste;

@ApplicationScoped
public class KabalTjeneste {

    private KlageVurderingTjeneste klageVurderingTjeneste;
    private BehandlingRepository behandlingRepository;
    private KabalDokumenter kabalDokumenter;
    private VergeRepository vergeRepository;
    private PersoninfoAdapter personinfoAdapter;
    private HistorikkinnslagRepository historikkinnslagRepository;
    private BehandlendeEnhetTjeneste behandlendeEnhetTjeneste;
    private KabalKlient kabalKlient;

    KabalTjeneste() {
        // for CDI proxy
    }

    @Inject
    public KabalTjeneste(PersoninfoAdapter personinfoAdapter,
                         KabalKlient kabalKlient,
                         BehandlingRepository behandlingRepository,
                         KabalDokumenter kabalDokumenter,
                         VergeRepository vergeRepository,
                         KlageVurderingTjeneste klageVurderingTjeneste,
                         BehandlendeEnhetTjeneste behandlendeEnhetTjeneste,
                         HistorikkinnslagRepository historikkinnslagRepository) {
        this.personinfoAdapter = personinfoAdapter;
        this.klageVurderingTjeneste = klageVurderingTjeneste;
        this.behandlingRepository = behandlingRepository;
        this.kabalDokumenter = kabalDokumenter;
        this.vergeRepository = vergeRepository;
        this.historikkinnslagRepository = historikkinnslagRepository;
        this.behandlendeEnhetTjeneste = behandlendeEnhetTjeneste;
        this.kabalKlient = kabalKlient;
    }

    public void sendKlageTilKabal(Behandling klageBehandling, KlageHjemmel hjemmel) {
        if (!BehandlingType.KLAGE.equals(klageBehandling.getType())) {
            throw new IllegalArgumentException("Utviklerfeil: Prøver sende noe annet enn klage til Kabal!");
        }
        var resultat = klageVurderingTjeneste.hentKlageVurderingResultat(klageBehandling, KlageVurdertAv.NFP).orElseThrow();
        var brukHjemmel = Optional.ofNullable(hjemmel)
            .or(() -> Optional.ofNullable(resultat.getKlageHjemmel()))
            .orElseGet(() -> KlageHjemmel.standardHjemmelForYtelse(klageBehandling.getFagsakYtelseType()));
        var enhet = utledEnhet(klageBehandling.getFagsak());
        var klageMottattDato  = klageVurderingTjeneste.getKlageMottattDato(klageBehandling)
            .orElseGet(() -> klageBehandling.getOpprettetTidspunkt().toLocalDate());
        var sakenGjelder = utledSakenGjelder(klageBehandling);
        var fullmektig = utledFullmektig(klageBehandling, Optional.of(resultat.getKlageResultat()));
        var dokumentReferanser = kabalDokumenter.finnDokumentReferanserForKlage(klageBehandling.getId(),
            klageBehandling.getSaksnummer(), resultat.getKlageResultat(), brukHjemmel);
        var request = TilKabalDto.klage(klageBehandling, sakenGjelder, fullmektig, enhet, dokumentReferanser,
            klageMottattDato, List.of(brukHjemmel.getKabal()), resultat.getBegrunnelse());
        kabalKlient.sendTilKabal(request);
    }

    public void lagreKlageUtfallFraKabal(Behandling behandling, BehandlingLås lås, KabalUtfall utfall) {
        var builder = klageVurderingTjeneste.hentKlageVurderingResultatBuilder(behandling, KlageVurdertAv.NK)
            .medKlageVurdering(klageVurderingFraUtfall(utfall))
            .medKlageVurderingOmgjør(klageVurderingOmgjørFraUtfall(utfall));
        klageVurderingTjeneste.oppdaterBekreftetVurderingAksjonspunkt(behandling, lås, builder, KlageVurdertAv.NK);
        opprettHistorikkinnslagKlage(behandling, utfall);
    }

    public void fjerneKabalFlagg(Behandling behandling) {
        klageVurderingTjeneste.oppdaterKlageMedKabalReferanse(behandling.getId(), null);
    }

    public void settKabalReferanse(Behandling behandling, String kabalReferanse) {
        if (BehandlingType.KLAGE.equals(behandling.getType())) {
            klageVurderingTjeneste.oppdaterKlageMedKabalReferanse(behandling.getId(), kabalReferanse);
        }
    }

    private String utledEnhet(Fagsak fagsak) {
        return behandlendeEnhetTjeneste.finnBehandlendeEnhetFra(behandlingRepository.hentSisteYtelsesBehandlingForFagsakId(fagsak.getId()).orElseThrow()).enhetId();
    }

    private TilKabalDto.Klager utledSakenGjelder(Behandling behandling) {
        var klagerPart = utledPartId(behandling.getAktørId());
        return new TilKabalDto.Klager(klagerPart);
    }

    private TilKabalDto.Fullmektig utledFullmektig(Behandling behandling, Optional<KlageResultatEntitet> resultat) {
        var verge = vergeRepository.hentAggregat(behandling.getId())
            .or(() -> resultat.flatMap(KlageResultatEntitet::getPåKlagdBehandlingId).flatMap(b -> vergeRepository.hentAggregat(b)))
            .flatMap(VergeAggregat::getVerge);
        if (verge.flatMap(VergeEntitet::getVergeOrganisasjon).isPresent()) {
            var vergeOrganisasjon = verge.flatMap(VergeEntitet::getVergeOrganisasjon).orElseThrow();
            var partId = new TilKabalDto.PartId(TilKabalDto.PartsType.VIRKSOMHET, vergeOrganisasjon.getOrganisasjonsnummer());
            return new TilKabalDto.Fullmektig(partId, null);
        } else if (verge.flatMap(VergeEntitet::getBruker).isPresent()) {
            var vergeBruker = verge.flatMap(VergeEntitet::getBruker).orElseThrow();
            return new TilKabalDto.Fullmektig(utledPartId(vergeBruker.getAktørId()), null);
        } else {
            return null;
        }
    }

    private TilKabalDto.PartId utledPartId(AktørId aktørId) {
        return new TilKabalDto.PartId(TilKabalDto.PartsType.PERSON,
            personinfoAdapter.hentFnr(aktørId).map(PersonIdent::getIdent).orElseThrow());
    }

    private void opprettHistorikkinnslagKlage(Behandling behandling, KabalUtfall utfall) {
        var klageVurdering = klageVurderingFraUtfall(utfall);
        var klageVurderingOmgjør = klageVurderingOmgjørFraUtfall(utfall);
        var resultat = KlageVurderingTjeneste.historikkResultatForKlageVurdering(klageVurdering, KlageVurdertAv.NK, klageVurderingOmgjør);

        var historikkinnslag = new Historikkinnslag.Builder()
            .medAktør(HistorikkAktør.VEDTAKSLØSNINGEN)
            .medBehandlingId(behandling.getId())
            .medFagsakId(behandling.getFagsakId())
            .medTittel("Klagebehandling KA")
            .addLinje(fraTilEquals("Ytelsesvedtak", null, resultat))
            .build();
        historikkinnslagRepository.lagre(historikkinnslag);
    }

    public void opprettHistorikkinnslagAnkerelatert(Behandling behandling, KabalUtfall utfall, Optional<JournalpostId> journalpostId) {
        var dokumentlenker = journalpostId.map(kabalDokumenter::lagDokumentLinkForAnkeBrev).map(List::of).orElse(List.of());
        var utfallstekst = "Utfall: " + utfall.name().replace("_", " ").toLowerCase();

        var historikkinnslag = new Historikkinnslag.Builder()
            .medAktør(HistorikkAktør.VEDTAKSLØSNINGEN)
            .medBehandlingId(behandling.getId())
            .medFagsakId(behandling.getFagsakId())
            .medTittel("Ankebehandling")
            .addLinje(utfallstekst)
            .medDokumenter(dokumentlenker)
            .build();
        historikkinnslagRepository.lagre(historikkinnslag);
    }

    private KlageVurdering klageVurderingFraUtfall(KabalUtfall utfall) {
        return switch (utfall) {
            case STADFESTELSE, INNSTILLING_STADFESTELSE -> KlageVurdering.STADFESTE_YTELSESVEDTAK;
            case AVVIST, INNSTILLING_AVVIST -> KlageVurdering.AVVIS_KLAGE;
            case OPPHEVET -> KlageVurdering.OPPHEVE_YTELSESVEDTAK;
            case MEDHOLD, DELVIS_MEDHOLD, UGUNST -> KlageVurdering.MEDHOLD_I_KLAGE;
            case RETUR, TRUKKET, HENLAGT, HEVET, MEDHOLD_ETTER_FVL_35, GJENOPPTATT_OPPHEVET,
                 GJENOPPTATT_DELVIS_ELLER_FULLT_MEDHOLD -> throw new IllegalStateException("Utviklerfeil forsøker lagre klage med utfall " + utfall);
        };
    }

    private KlageVurderingOmgjør klageVurderingOmgjørFraUtfall(KabalUtfall utfall) {
        return switch (utfall) {
            case MEDHOLD -> KlageVurderingOmgjør.GUNST_MEDHOLD_I_KLAGE;
            case DELVIS_MEDHOLD -> KlageVurderingOmgjør.DELVIS_MEDHOLD_I_KLAGE;
            case UGUNST -> KlageVurderingOmgjør.UGUNST_MEDHOLD_I_KLAGE;
            default -> KlageVurderingOmgjør.UDEFINERT;
        };
    }

    public void lagHistorikkinnslagForBrevSendt(Behandling behandling, JournalpostId journalpostId) {
        kabalDokumenter.lagHistorikkinnslagForBrevSendt(behandling, journalpostId);
    }

}
