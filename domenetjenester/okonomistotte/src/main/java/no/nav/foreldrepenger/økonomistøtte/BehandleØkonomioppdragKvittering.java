package no.nav.foreldrepenger.økonomistøtte;

import java.util.Comparator;
import java.util.List;
import java.util.Properties;
import java.util.stream.Collectors;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.context.control.ActivateRequestContext;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import no.nav.foreldrepenger.behandlingslager.økonomioppdrag.Oppdrag110;
import no.nav.foreldrepenger.behandlingslager.økonomioppdrag.OppdragKvittering;
import no.nav.foreldrepenger.behandlingslager.økonomioppdrag.ØkonomioppdragRepository;
import no.nav.vedtak.felles.prosesstask.api.ProsessTaskStatus;
import no.nav.vedtak.felles.prosesstask.api.ProsessTaskTjeneste;
import no.nav.vedtak.mapper.json.DefaultJsonMapper;

@ApplicationScoped
@ActivateRequestContext
@Transactional
public class BehandleØkonomioppdragKvittering {

    public static final String ØKONOMI_OPPDRAG_KVITTERING = "ØKONOMI_OPPDRAG_KVITTERING";

    private ProsessTaskTjeneste taskTjeneste;
    private ØkonomioppdragRepository økonomioppdragRepository;

    private static final Logger LOG = LoggerFactory.getLogger(BehandleØkonomioppdragKvittering.class);

    BehandleØkonomioppdragKvittering() {
        // for CDI
    }

    @Inject
    public BehandleØkonomioppdragKvittering(ProsessTaskTjeneste taskTjeneste,
                                            ØkonomioppdragRepository økonomioppdragRepository) {
        this.taskTjeneste = taskTjeneste;
        this.økonomioppdragRepository = økonomioppdragRepository;
    }

    /**
     * Finn tilsvarende oppdrag som venter på kvittering
     * og behandle det
     *
     * @param kvittering Kvittering fra oppdragssystemet
     */
    public void behandleKvittering(ØkonomiKvittering kvittering) {
        behandleKvittering(kvittering, true);
    }

    public void behandleKvittering(ØkonomiKvittering kvittering, boolean oppdaterProsesstask) {
        var behandlingId = kvittering.getBehandlingId();
        LOG.info("Behandler økonomikvittering med resultatkode: {} i behandling: {}", kvittering.getAlvorlighetsgrad(), behandlingId);

        LOG.info("Letter etter oppdrag uten kvittering for behandling {} og fagsystemId {}.", behandlingId, kvittering.getFagsystemId());
        var oppdragUtenKvittering = økonomioppdragRepository.hentOppdragUtenKvittering(kvittering.getFagsystemId(), behandlingId);
        LOG.debug("Oppdrag uten kvittering: {}", oppdragUtenKvittering);

        var oppdragKvittering = OppdragKvittering.builder()
            .medAlvorlighetsgrad(kvittering.getAlvorlighetsgrad())
            .medMeldingKode(kvittering.getMeldingKode())
            .medBeskrMelding(kvittering.getBeskrMelding())
            .medOppdrag110(oppdragUtenKvittering)
            .build();

        økonomioppdragRepository.lagre(oppdragKvittering);

        var oppdragskontroll = oppdragUtenKvittering.getOppdragskontroll();
        LOG.debug("Fant oppdragskontroll: {}", oppdragskontroll);

        var erAlleKvitteringerMottatt = sjekkAlleKvitteringMottatt(oppdragskontroll.getOppdrag110Liste());

        if (erAlleKvitteringerMottatt) {
            LOG.info("Alle økonomioppdrag-kvitteringer er mottatt for behandling: {}", behandlingId);
            oppdragskontroll.setVenterKvittering(false);
            økonomioppdragRepository.lagre(oppdragskontroll);

            if (!oppdaterProsesstask) {
                LOG.info("Oppdaterer ikke prosesstask.");
                return;
            }

            //Dersom kvittering viser positivt resultat: La Behandlingskontroll/TaskManager fortsette behandlingen - trigger prosesstask Behandling.Avslutte hvis brev er bekreftet levert
            var alleViserPositivtResultat = erAlleKvitteringerMedPositivtResultat(oppdragskontroll.getOppdrag110Liste());
            var prosessTaskId = oppdragskontroll.getProsessTaskId();
            var prosessTaskData = taskTjeneste.hent(prosessTaskId);
            if (prosessTaskData.getStatus() == ProsessTaskStatus.VENTER_SVAR) {
                if (alleViserPositivtResultat) {
                    LOG.info("Alle økonomioppdrag-kvitteringer viser positivt resultat for behandling: {}", behandlingId);
                    taskTjeneste.mottaHendelse(prosessTaskId, ØKONOMI_OPPDRAG_KVITTERING, new Properties());
                } else {
                    LOG.warn("Ikke alle økonomioppdrag-kvitteringer viser positivt resultat for behandling: {}", behandlingId);
                    var feil = new NegativeKvitteringFeil("Det finnes negativ kvittering for minst en av oppdragsmottakerne.");
                    taskTjeneste.setVentendeTaskFeilet(prosessTaskData.getId(), DefaultJsonMapper.toJson(feil));
                }
            }
        }
    }

    private record NegativeKvitteringFeil(String feilmelding) { }

    private boolean sjekkAlleKvitteringMottatt(List<Oppdrag110> oppdrag110Liste) {
        if (oppdrag110Liste.isEmpty()) {
            throw new IllegalStateException("Det forventes at oppdrag110 finnes.");
        }
        return oppdrag110Liste.stream().noneMatch(Oppdrag110::venterKvittering);
    }

    private boolean erAlleKvitteringerMedPositivtResultat(List<Oppdrag110> oppdrag110Liste) {
        if (oppdrag110Liste.isEmpty()) {
            throw new IllegalStateException("Det forventes at oppdrag110 finnes.");
        }
        var grupperteOppdrag = oppdrag110Liste.stream().collect(Collectors.groupingBy(Oppdrag110::getFagsystemId));
        for (var entry : grupperteOppdrag.entrySet()) {
            var sisteOppdrag = entry.getValue().stream().max(Comparator.comparing(Oppdrag110::getOpprettetTidspunkt)).orElseThrow();
            if (!OppdragKvitteringTjeneste.harPositivKvittering(sisteOppdrag)) {
                return false;
            }
        }
        return true;
    }
}
