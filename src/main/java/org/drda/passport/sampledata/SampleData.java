package org.drda.passport.sampledata;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import org.drda.passport.audit.AuditLog;
import org.drda.passport.audit.AuditLogRepository;
import org.drda.passport.block.Block;
import org.drda.passport.block.BlockRepository;
import org.drda.passport.common.IndiaTime;
import org.drda.passport.contractor.Contractor;
import org.drda.passport.contractor.ContractorRepository;
import org.drda.passport.dispute.Dispute;
import org.drda.passport.dispute.DisputeRepository;
import org.drda.passport.dispute.MessageRepository;
import org.drda.passport.dispute.RecordMessage;
import org.drda.passport.notification.NotificationService;
import org.drda.passport.report.Cause;
import org.drda.passport.report.DefectCategory;
import org.drda.passport.report.DelayReason;
import org.drda.passport.report.Report;
import org.drda.passport.report.ReportRepository;
import org.drda.passport.report.ReportStatus;
import org.drda.passport.report.ReportType;
import org.drda.passport.report.Severity;
import org.drda.passport.scoring.ScoreService;
import org.drda.passport.user.Role;
import org.drda.passport.user.User;
import org.drda.passport.user.UserRepository;
import org.drda.passport.work.Work;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Fills an empty database with made-up people and works, only in the "demo" profile.
 * Dates are counted back from today, so the examples stay useful on any day.
 */
@Component
@Profile("demo")
public class SampleData implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(SampleData.class);

    private final UserRepository users;
    private final BlockRepository blocks;
    private final ContractorRepository contractors;
    private final ReportRepository reports;
    private final DisputeRepository disputes;
    private final MessageRepository messages;
    private final NotificationService notifications;
    private final AuditLogRepository audit;
    private final ScoreService scores;
    private final SampleRecords add;
    private final PasswordEncoder encoder;
    private final String password;

    private String passwordHash;
    private Block melur;
    private Block vadipatti;
    private Block kallikudi;
    private Block usilampatti;
    private Block thirumangalam;
    private User senthil;
    private User anitha;
    private User dinesh;

    public SampleData(UserRepository users, BlockRepository blocks, ContractorRepository contractors,
                      ReportRepository reports, DisputeRepository disputes, MessageRepository messages,
                      NotificationService notifications, AuditLogRepository audit, ScoreService scores,
                      SampleRecords add, PasswordEncoder encoder, @Value("${app.sample-password}") String password) {
        this.users = users;
        this.blocks = blocks;
        this.contractors = contractors;
        this.reports = reports;
        this.disputes = disputes;
        this.messages = messages;
        this.notifications = notifications;
        this.audit = audit;
        this.scores = scores;
        this.add = add;
        this.encoder = encoder;
        this.password = password;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (users.count() > 0) {
            return;
        }
        passwordHash = encoder.encode(password);
        addPeopleAndBlocks();
        addVaigai();
        addKeelavasal();
        addMeenatchi();
        addAlagar();
        addThenmalai();
        addPeriyar();
        addSirumalai();
        addKottai();
        addAuditEntries();
        addScoreHistory();
        log.info("Sample data was added");
    }

    private void addPeopleAndBlocks() {
        user("A. Rajan", "admin", Role.ADMIN, null);
        user("V. Meenakshi", "decision", Role.DECISION_OFFICER, null);
        User kavitha = user("R. Kavitha", "officer1", Role.REVIEWING_OFFICER, null);
        User prabhakaran = user("S. Prabhakaran", "officer2", Role.REVIEWING_OFFICER, null);
        senthil = user("M. Senthil", "engineer1", Role.FIELD_ENGINEER, null);
        anitha = user("P. Anitha", "engineer2", Role.FIELD_ENGINEER, null);
        dinesh = user("K. Dinesh", "engineer3", Role.FIELD_ENGINEER, null);

        melur = block("Melur", kavitha);
        vadipatti = block("Vadipatti", kavitha);
        kallikudi = block("Kallikudi", kavitha);
        usilampatti = block("Usilampatti", prabhakaran);
        thirumangalam = block("Thirumangalam", prabhakaran);
    }

    /** Three finished works that each score 83, for different reasons. The first is the example on the website. */
    private void addVaigai() {
        Contractor vaigai = contractor("Vaigai Civil Works", "வைகை கட்டுமானப் பணிகள்", "DRDA-2019-0147", "Class II");
        user("T. Selvam", "vaigai", Role.CONTRACTOR, vaigai);

        Work road = add.work("Panchayat road, Kottampatti to Melur", vaigai, melur, senthil, 2_000_000, 350, 200);
        add.extension(road, 180, 30, DelayReason.LABOUR, Cause.CONTRACTOR);
        add.inspection(road, 150, "Road edge is breaking at two places near the culvert.",
                add.defect(DefectCategory.WORKMANSHIP, Severity.MAJOR, "Road edge not compacted for 40 metres"));
        add.delay(road, 215, 30, DelayReason.LABOUR, Cause.CONTRACTOR);
        add.penalty(road, 290, 20_000, "Work finished after the agreed date");
        add.complete(road, 230);

        Work tank = add.work("Overhead water tank, Karungalakudi", vaigai, melur, senthil, 3_200_000, 620, 240);
        add.inspection(tank, 170, "Hairline cracks seen on two columns. Load test advised.",
                add.defect(DefectCategory.STRUCTURAL, Severity.CRITICAL, "Cracks on two support columns"));
        add.extension(tank, 200, 20, DelayReason.MATERIAL, Cause.CONTRACTOR);
        add.penalty(tank, 245, 80_000, "Columns had to be tested again");
        add.complete(tank, 255);

        Work school = add.work("School compound wall, Vellalapatti", vaigai, vadipatti, anitha, 1_400_000, 480, 150);
        add.inspection(school, 100, "Bricks differ in size and the plaster is uneven.",
                add.defect(DefectCategory.MATERIALS, Severity.MAJOR, "Bricks below the agreed grade"),
                add.defect(DefectCategory.FINISHING, Severity.MAJOR, "Plaster is loose on the north side"));
        add.extension(school, 120, 10, DelayReason.MATERIAL, Cause.CONTRACTOR);
        add.extension(school, 145, 10, DelayReason.LABOUR, Cause.CONTRACTOR);
        add.penalty(school, 160, 42_000, "Bricks did not match the sample");
        add.complete(school, 168);

        Work drain = add.work("Storm water drain, Alanganallur", vaigai, vadipatti, anitha, 1_850_000, 90, 180);
        add.progress(drain, 60, 25, "Earthwork is complete for the first 300 metres.");
        add.progress(drain, 12, 45, "Concrete lining is in place for 220 metres.");
        add.undecided(drain, ReportType.INSPECTION, ReportStatus.SUBMITTED, 4, report -> add.fillInspection(report,
                "Lining checked from 0 to 220 metres. Slope and thickness match the drawing."));
    }

    private void addKeelavasal() {
        Contractor keelavasal = contractor("Keelavasal Constructions", "கீழவாசல் கட்டுமானம்", "DRDA-2014-0032", "Class I");

        Work bridge = add.work("Footbridge over Periyar canal", keelavasal, vadipatti, anitha, 7_600_000, 1300, 360);
        add.inspection(bridge, 200, "Pillars and deck match the drawing.");
        add.complete(bridge, 352);

        Work centre = add.work("Community hall, Usilampatti", keelavasal, usilampatti, anitha, 5_800_000, 860, 300);
        Report check = add.inspection(centre, 180, "Two window frames do not close.",
                add.defect(DefectCategory.FINISHING, Severity.MINOR, "Two window frames do not close"));
        add.fixed(centre, 200, check);
        add.complete(centre, 298);

        Work road = add.work("Link road, Checkanurani", keelavasal, thirumangalam, dinesh, 4_400_000, 560, 210);
        add.inspection(road, 120, "Layer thickness was measured at five points and is correct.");
        add.delay(road, 150, 18, DelayReason.WEATHER, Cause.NATURAL);
        add.extension(road, 155, 18, DelayReason.WEATHER, Cause.NATURAL);
        add.complete(road, 226);

        Work clinic = add.work("Primary health centre repairs, Kallikudi", keelavasal, kallikudi, senthil, 2_700_000, 330, 150);
        add.inspection(clinic, 90, "Roof and flooring are complete. No leaks after a water test.");
        add.complete(clinic, 147);

        Work market = add.work("Weekly market shed, Melur", keelavasal, melur, senthil, 3_900_000, 160, 175);
        add.progress(market, 80, 40, "Foundations and columns are complete.");
        add.progress(market, 9, 85, "Roof sheets are fixed. Flooring remains.");
    }

    /** All three flags: an abandoned work, repeated delays and the same defect in two works. */
    private void addMeenatchi() {
        Contractor meenatchi = contractor("Sri Meenatchi Builders", "ஸ்ரீ மீனாட்சி பில்டர்ஸ்", "DRDA-2017-0098", "Class II");
        user("G. Murugan", "meenatchi", Role.CONTRACTOR, meenatchi);

        Work drain = add.work("Roadside drain, Usilampatti bazaar", meenatchi, usilampatti, anitha, 2_500_000, 640, 180);
        Report slope = add.inspection(drain, 120, "Water stands in the drain after rain. The slope is wrong.",
                add.defect(DefectCategory.DRAINAGE, Severity.CRITICAL, "Water flows back towards the houses"),
                add.defect(DefectCategory.MATERIALS, Severity.MAJOR, "Cover slabs are thinner than agreed"));
        add.extension(drain, 150, 30, DelayReason.LABOUR, Cause.CONTRACTOR);
        add.extension(drain, 200, 30, DelayReason.FUNDS, Cause.CONTRACTOR);
        add.delay(drain, 240, 72, DelayReason.FUNDS, Cause.CONTRACTOR);
        add.penalty(drain, 248, 100_000, "Work finished late and slabs were rejected");
        add.complete(drain, 252);

        Work well = add.work("Open well renovation, Peraiyur", meenatchi, thirumangalam, dinesh, 1_600_000, 430, 160);
        add.progress(well, 320, 35, "Desilting is complete. No workers at the site this week.");
        add.delay(well, 130, 45, DelayReason.LABOUR, Cause.CONTRACTOR);
        add.abandon(well, 175, Cause.CONTRACTOR, "No workers came to the site for 45 days, and three notices were not answered.");

        Work culvert = add.work("Box culvert, Thirumangalam", meenatchi, thirumangalam, dinesh, 3_000_000, 400, 200);
        Report outlet = add.inspection(culvert, 150, "The outlet is blocked and the side wall has moved.",
                add.defect(DefectCategory.DRAINAGE, Severity.CRITICAL, "Outlet is lower than the stream bed"),
                add.defect(DefectCategory.STRUCTURAL, Severity.MAJOR, "Side wall has moved by 3 cm"));
        add.extension(culvert, 180, 40, DelayReason.EQUIPMENT, Cause.CONTRACTOR);
        add.delay(culvert, 260, 90, DelayReason.EQUIPMENT, Cause.CONTRACTOR);
        add.penalty(culvert, 285, 150_000, "Repeated notices about the outlet");
        add.complete(culvert, 290);
        // One photo in two records, so the risk alerts have an example of a reused file.
        add.samePhoto(slope, outlet);

        Work path = add.work("Paver block street, Elumalai", meenatchi, usilampatti, anitha, 900_000, 170, 150);
        add.progress(path, 100, 20, "Base layer is complete on one side.");
        add.progress(path, 25, 55, "Paver blocks are laid on half of the street.");
        add.undecided(path, ReportType.DELAY, ReportStatus.SUBMITTED, 6, report -> {
            add.fillDelay(report, 20, DelayReason.MATERIAL, Cause.CONTRACTOR);
            report.setDescription("Paver blocks were ordered late.");
        });

        Work toilet = add.work("Public toilet block, Sedapatti", meenatchi, usilampatti, anitha, 1_100_000, 60, 140);
        add.progress(toilet, 20, 15, "Foundation is complete.");
        Report returned = add.undecided(toilet, ReportType.INSPECTION, ReportStatus.RETURNED, 10,
                report -> add.fillInspection(report, "Foundation checked."));
        returned.setReturnReason("Add the depth and width you measured, and a photo that shows the scale.");
        notifications.tell(anitha, "Your inspection report was returned: " + toilet.getTitle() + ".",
                "/reports/" + returned.getId());
    }

    private void addAlagar() {
        Contractor alagar = contractor("Alagar Infra Works", "அழகர் இன்ஃப்ரா", "DRDA-2018-0121", "Class II");

        Work road = add.work("Cement road, Alagarkoil", alagar, melur, senthil, 2_200_000, 700, 180);
        Report check = add.inspection(road, 110, "Surface is rough for about 60 metres.",
                add.defect(DefectCategory.WORKMANSHIP, Severity.MAJOR, "Surface is rough for 60 metres"));
        add.fixed(road, 132, check);
        add.delay(road, 195, 18, DelayReason.LABOUR, Cause.CONTRACTOR);
        add.extension(road, 175, 18, DelayReason.LABOUR, Cause.CONTRACTOR);
        add.complete(road, 199);

        Work wall = add.work("Retaining wall, Kidaripatti", alagar, melur, senthil, 1_300_000, 520, 140);
        add.inspection(wall, 90, "Weep holes are missing in one section.",
                add.defect(DefectCategory.DRAINAGE, Severity.MAJOR, "No weep holes for 12 metres"),
                add.defect(DefectCategory.MATERIALS, Severity.MAJOR, "Stones smaller than agreed in the base"));
        add.extension(wall, 130, 25, DelayReason.MATERIAL, Cause.CONTRACTOR);
        add.penalty(wall, 160, 19_500, "Weep holes were left out");
        add.complete(wall, 163);

        Work library = add.work("Village library, Kallikudi", alagar, kallikudi, senthil, 1_900_000, 380, 190);
        add.inspection(library, 120, "Wiring is not in conduits in one room.",
                add.defect(DefectCategory.SAFETY, Severity.CRITICAL, "Open wiring in the reading room"));
        add.delay(library, 200, 38, DelayReason.EQUIPMENT, Cause.CONTRACTOR);
        add.extension(library, 185, 38, DelayReason.EQUIPMENT, Cause.CONTRACTOR);
        add.penalty(library, 224, 38_000, "Wiring had to be done again");
        add.complete(library, 226);

        Work pipeline = add.work("Drinking water pipeline, Kallikudi", alagar, kallikudi, senthil, 2_600_000, 140, 155);
        add.progress(pipeline, 70, 50, "Pipes are laid for 1.2 km.");
        add.progress(pipeline, 7, 90, "Pressure test is done for all but the last street.");
        add.undecided(pipeline, ReportType.EXTENSION, ReportStatus.SUBMITTED, 3, report -> {
            report.setExtraDays(15);
            report.setExtensionReason(DelayReason.LAND_OR_APPROVAL);
            report.setCause(Cause.DEPARTMENT);
            report.setDescription("Permission to cut the state highway is still pending.");
        });
    }

    /** One finished work is not enough for a score. */
    private void addThenmalai() {
        Contractor thenmalai = contractor("Thenmalai Contractors", "தென்மலை ஒப்பந்ததாரர்", "DRDA-2025-0203", "Class III");

        Work kitchen = add.work("Noon meal kitchen, Vadipatti", thenmalai, vadipatti, anitha, 800_000, 300, 120);
        add.inspection(kitchen, 80, "Walls and roof are sound. The chimney works.");
        add.complete(kitchen, 118);

        Work bus = add.work("Bus shelter, Sholavandan", thenmalai, vadipatti, anitha, 650_000, 75, 100);
        add.progress(bus, 30, 30, "Columns are complete.");
        add.undecided(bus, ReportType.INSPECTION, ReportStatus.DRAFT, 2,
                report -> add.fillInspection(report, "Column spacing measured."));
    }

    /** Has an open dispute. The officer of the block verified the record, so the other officer decides. */
    private void addPeriyar() {
        Contractor periyar = contractor("Periyar Rural Works", "பெரியார் ஊரகப் பணிகள்", "DRDA-2020-0165", "Class III");
        User owner = user("N. Karthik", "periyar", Role.CONTRACTOR, periyar);

        Work tank = add.work("Village tank bund strengthening, Melur", periyar, melur, senthil, 1_700_000, 590, 160);
        add.inspection(tank, 100, "Soil on the bund is loose and has slipped in one place.",
                add.defect(DefectCategory.WORKMANSHIP, Severity.CRITICAL, "Bund has slipped for 15 metres"),
                add.defect(DefectCategory.MATERIALS, Severity.CRITICAL, "Water seeps through because the soil has too much sand"));
        add.delay(tank, 170, 32, DelayReason.EQUIPMENT, Cause.CONTRACTOR);
        add.extension(tank, 158, 32, DelayReason.EQUIPMENT, Cause.CONTRACTOR);
        add.penalty(tank, 185, 51_000, "Bund slipped after the first rain");
        add.complete(tank, 192);

        Work office = add.work("Panchayat office repairs, Kallikudi", periyar, kallikudi, senthil, 950_000, 410, 100);
        add.inspection(office, 70, "Paint is peeling and one door is damaged.",
                add.defect(DefectCategory.FINISHING, Severity.MAJOR, "Paint is peeling in three rooms"),
                add.defect(DefectCategory.MATERIALS, Severity.CRITICAL, "Main door frame has termites"));
        add.extension(office, 95, 25, DelayReason.FUNDS, Cause.CONTRACTOR);
        add.delay(office, 121, 25, DelayReason.FUNDS, Cause.CONTRACTOR);
        add.penalty(office, 122, 38_000, "Door and paint did not match the order");
        add.complete(office, 125);

        Work canal = add.work("Field channel lining, Vadipatti", periyar, vadipatti, anitha, 1_500_000, 214, 140);
        add.inspection(canal, 90, "Lining is complete for 400 metres. Joints leak and a side wall has cracked.",
                add.defect(DefectCategory.WORKMANSHIP, Severity.MAJOR, "Two joints leak"),
                add.defect(DefectCategory.STRUCTURAL, Severity.CRITICAL, "Side wall has cracked for 6 metres"));
        add.extension(canal, 135, 25, DelayReason.LABOUR, Cause.CONTRACTOR);
        Report disputed = add.delay(canal, 199, 60, DelayReason.LABOUR, Cause.CONTRACTOR);
        add.complete(canal, 200);
        raiseDispute(disputed, owner, "The delay was not caused by us. The channel was under water after the heavy "
                + "rain, and the department asked us to stop work for two months. Please check the rainfall "
                + "register and the letter from the block office.");

        Work road = add.work("Gravel road, Thenkarai", periyar, vadipatti, anitha, 1_250_000, 175, 150);
        add.progress(road, 40, 70, "Gravel is spread. Rolling remains.");
        add.progress(road, 6, 100, "Rolling is complete.");
        add.undecided(road, ReportType.COMPLETION, ReportStatus.SUBMITTED, 5,
                report -> report.setDescription("All work is complete and measured."));
    }

    private void addSirumalai() {
        Contractor sirumalai = contractor("Sirumalai Engineering", "சிறுமலை இன்ஜினியரிங்", "DRDA-2016-0074", "Class I");

        Work dam = add.work("Check dam, Sathaiyar stream", sirumalai, vadipatti, anitha, 6_400_000, 780, 270);
        add.inspection(dam, 150, "Foundation depth is correct. Concrete cubes passed the test.");
        add.delay(dam, 275, 12, DelayReason.EQUIPMENT, Cause.CONTRACTOR);
        add.complete(dam, 282);

        Work hostel = add.work("Student hostel repairs, Thirumangalam", sirumalai, thirumangalam, dinesh, 2_300_000, 450, 160);
        Report check = add.inspection(hostel, 100, "One water line leaks on the first floor.",
                add.defect(DefectCategory.WORKMANSHIP, Severity.MINOR, "Leak in a first-floor water line"));
        add.fixed(hostel, 112, check);
        add.complete(hostel, 156);

        Work solar = add.work("Solar street lights, Usilampatti", sirumalai, usilampatti, anitha, 1_750_000, 210, 90);
        add.inspection(solar, 60, "All 48 lights work after dark. Poles are upright.");
        add.complete(solar, 88);
    }

    /** One work stopped because land was not available, so it is left out of the score. */
    private void addKottai() {
        Contractor kottai = contractor("Kottai Road Works", "கோட்டை சாலைப் பணிகள்", "DRDA-2021-0181", "Class III");

        Work street = add.work("Street resurfacing, Thirumangalam", kottai, thirumangalam, dinesh, 1_200_000, 420, 110);
        add.inspection(street, 80, "Surface is even. Edges need trimming.",
                add.defect(DefectCategory.FINISHING, Severity.MINOR, "Edges need trimming"));
        add.complete(street, 109);

        Work bypass = add.work("Approach road, Kappalur", kottai, thirumangalam, dinesh, 2_100_000, 360, 200);
        add.progress(bypass, 280, 20, "First 200 metres are levelled.");
        add.abandon(bypass, 110, Cause.DEPARTMENT, "The land for the last section could not be acquired.");

        Work lane = add.work("Concrete lane, Peraiyur", kottai, thirumangalam, dinesh, 980_000, 0, 90);
        lane.setProgressPercent(0);
    }

    private void raiseDispute(Report report, User owner, String explanation) {
        LocalDateTime raisedAt = IndiaTime.now().minusDays(3);
        Dispute dispute = new Dispute();
        dispute.setReport(report);
        dispute.setRaisedBy(owner);
        dispute.setExplanation(explanation);
        dispute.setCreatedAt(raisedAt);
        disputes.save(dispute);

        RecordMessage message = new RecordMessage();
        message.setReport(report);
        message.setDispute(dispute);
        message.setAuthor(owner);
        message.setBody(explanation);
        message.setCreatedAt(raisedAt);
        messages.save(message);

        users.findByRoleAndActiveTrueOrderByName(Role.REVIEWING_OFFICER).stream()
                .filter(officer -> !officer.getId().equals(report.getVerifiedBy().getId()))
                .forEach(officer -> notifications.tell(officer, "A dispute needs a decision: "
                        + report.getWork().getTitle() + ".", "/disputes/" + dispute.getId()));
    }

    /** The entries that the website would have written itself, in the order of their dates. */
    private void addAuditEntries() {
        List<AuditLog> entries = new ArrayList<>();
        for (Report report : reports.findAll()) {
            if (report.getStatus() != ReportStatus.DRAFT) {
                entries.add(entry(report.getCreatedBy(), "Submitted report", "Report", report.getId(), null,
                        report.getType().label() + ", " + report.getWork().getTitle(), report.getCreatedAt()));
            }
            if (report.getStatus() == ReportStatus.VERIFIED) {
                entries.add(entry(report.getVerifiedBy(), "Verified report", "Report", report.getId(),
                        ReportStatus.SUBMITTED.label(), "Verified", report.getVerifiedAt()));
            }
            if (report.getStatus() == ReportStatus.RETURNED) {
                entries.add(entry(report.getWork().getBlock().getReviewingOfficer(), "Returned report", "Report",
                        report.getId(), ReportStatus.SUBMITTED.label(), report.getReturnReason(),
                        report.getCreatedAt().plusDays(1)));
            }
        }
        for (Dispute dispute : disputes.findAll()) {
            entries.add(entry(dispute.getRaisedBy(), "Raised dispute", "Dispute", dispute.getId(), null,
                    dispute.getExplanation(), dispute.getCreatedAt()));
        }
        entries.sort(Comparator.comparing(AuditLog::getCreatedAt));
        audit.saveAll(entries);
    }

    private static AuditLog entry(User user, String action, String recordType, Long recordId, String oldValue,
                                  String newValue, LocalDateTime time) {
        AuditLog entry = new AuditLog();
        entry.setUser(user);
        entry.setAction(action);
        entry.setRecordType(recordType);
        entry.setRecordId(recordId);
        entry.setOldValue(oldValue);
        entry.setNewValue(newValue);
        entry.setCreatedAt(time);
        return entry;
    }

    /** Works out the score as it was on earlier dates, so the history chart has something to show. */
    private void addScoreHistory() {
        LocalDateTime now = IndiaTime.now();
        for (Long id : contractors.findAllIds()) {
            for (int monthsAgo : List.of(24, 18, 12, 9, 6, 4, 3, 2, 1)) {
                scores.recalculate(id, now.minusMonths(monthsAgo));
            }
            scores.recalculate(id);
        }
    }

    private User user(String name, String emailName, Role role, Contractor contractor) {
        User user = new User();
        user.setName(name);
        user.setEmail(emailName + "@drda.example");
        user.setPasswordHash(passwordHash);
        user.setRole(role);
        user.setContractor(contractor);
        user.setMustChangePassword(false);
        return users.save(user);
    }

    private Block block(String name, User officer) {
        Block block = new Block();
        block.setName(name);
        block.setReviewingOfficer(officer);
        return blocks.save(block);
    }

    private Contractor contractor(String name, String nameTamil, String number, String contractorClass) {
        Contractor contractor = new Contractor();
        contractor.setName(name);
        contractor.setNameTamil(nameTamil);
        contractor.setRegistrationNumber(number);
        contractor.setContractorClass(contractorClass);
        return contractors.save(contractor);
    }
}
