package com.ailearning.tracker.toolsnewsservice.service;

import com.ailearning.tracker.toolsnewsservice.model.CyberIncident;
import com.ailearning.tracker.toolsnewsservice.repository.CyberIncidentRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.scheduling.annotation.Scheduled;

@Service
public class CyberIntelligenceService {

    @Autowired
    private CyberIncidentRepository cyberIncidentRepository;

    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public CyberIntelligenceService() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(4500);
        factory.setReadTimeout(4500);
        this.restTemplate = new RestTemplate(factory);
    }

    @EventListener(ApplicationReadyEvent.class)
    public void onStartup() {
        try {
            if (cyberIncidentRepository.count() == 0) {
                seedVerifiedBaselineIntelligence();
            } else {
                // Normalize any previously seeded KEV rows (synthetic 12:00:00) or 2-digit RSS years (0026 -> 2026)
                List<CyberIncident> existing = cyberIncidentRepository.findAll();
                List<CyberIncident> toUpdate = new ArrayList<>();
                List<CyberIncident> toDelete = new ArrayList<>();
                for (CyberIncident inc : existing) {
                    if (inc.getPublishedAt() == null) continue;
                    boolean changed = false;
                    LocalDateTime dt = inc.getPublishedAt();
                    if (dt.getYear() < 100) {
                        dt = dt.withYear(dt.getYear() + 2000);
                        changed = true;
                    }
                    if (dt.getYear() < 2020 && inc.getTags() != null && inc.getTags().contains("nist-nvd")) {
                        toDelete.add(inc);
                        continue;
                    }
                    if (dt.getHour() == 12
                            && dt.getMinute() == 0
                            && dt.getSecond() == 0
                            && inc.getTags() != null
                            && inc.getTags().contains("cisa-kev")) {
                        dt = dt.toLocalDate().atStartOfDay();
                        changed = true;
                    }
                    if (changed) {
                        inc.setPublishedAt(dt);
                        toUpdate.add(inc);
                    }
                }
                if (!toDelete.isEmpty()) {
                    cyberIncidentRepository.deleteAll(toDelete);
                }
                if (!toUpdate.isEmpty()) {
                    cyberIncidentRepository.saveAll(toUpdate);
                }
            }
            syncTrustedFeeds();
        } catch (Exception e) {
            System.err.println("CyberIntelligenceService startup seed skipped: " + e.getMessage());
        }
    }

    @Scheduled(fixedRate = 900000)
    public void scheduledSyncTrustedFeeds() {
        syncTrustedFeeds();
    }

    public int syncTrustedFeeds() {
        int ingested = 0;

        // 1. Live CISA Known Exploited Vulnerabilities (KEV) Catalog Feed
        try {
            String kevUrl = "https://www.cisa.gov/sites/default/files/feeds/known_exploited_vulnerabilities.json";
            String response = restTemplate.getForObject(kevUrl, String.class);
            if (response != null) {
                JsonNode root = objectMapper.readTree(response);
                JsonNode vulns = root.path("vulnerabilities");
                if (vulns.isArray()) {
                    int maxToProcess = Math.min(vulns.size(), 10);
                    // KEV catalog typically orders newest last or first; take the most recent entries by dateAdded
                    List<JsonNode> list = new ArrayList<>();
                    vulns.forEach(list::add);
                    list.sort((a, b) -> b.path("dateAdded").asText("").compareTo(a.path("dateAdded").asText("")));

                    for (int i = 0; i < Math.min(maxToProcess, list.size()); i++) {
                        JsonNode v = list.get(i);
                        String cveId = v.path("cveID").asText("").trim();
                        String vendor = v.path("vendorProject").asText("").trim();
                        String product = v.path("product").asText("").trim();
                        String vulnName = v.path("vulnerabilityName").asText("").trim();
                        String dateAdded = v.path("dateAdded").asText("").trim();
                        String shortDesc = v.path("shortDescription").asText("").trim();
                        String requiredAction = v.path("requiredAction").asText("").trim();
                        String ransomwareUse = v.path("knownRansomwareCampaignUse").asText("Unknown").trim();

                        if (cveId.isEmpty() || vulnName.isEmpty()) continue;

                        LocalDateTime publishedAt = LocalDateTime.now();
                        try {
                            // CISA KEV provides dateAdded (date-only); store start-of-day without inventing a 12:00 clock time
                            publishedAt = LocalDate.parse(dateAdded).atStartOfDay();
                        } catch (Exception ignored) {}

                        boolean isRansomware = "Known".equalsIgnoreCase(ransomwareUse);
                        String category = isRansomware ? "Ransomware Attacks" : "Zero-Day Vulnerabilities";

                        CyberIncident incident = CyberIncident.builder()
                                .headline(cveId + ": " + vulnName)
                                .summary(shortDesc)
                                .publishedAt(publishedAt)
                                .source("CISA")
                                .sourceUrl("https://nvd.nist.gov/vuln/detail/" + cveId)
                                .threatCategory(category)
                                .affectedOrganization("Organizations deploying " + vendor + " " + product)
                                .affectedIndustry("Cross-Sector / Enterprise & Critical Infrastructure")
                                .affectedTechnology(vendor + " " + product)
                                .severity(isRansomware ? "Critical" : "High")
                                .aiRelated(false)
                                .threatStatus("CONFIRMED_INCIDENT")
                                .cveIds(cveId)
                                .attackType(isRansomware ? "Exploited Vulnerability / Ransomware Campaign" : "Actively Exploited Vulnerability")
                                .attackVector("Network / Public-Facing or Enterprise Software")
                                .affectedSystems(vendor + " " + product)
                                .mitreTechniques("T1190 - Exploit Public-Facing Application")
                                .defensiveActions(requiredAction)
                                .attributionStatus("Confirmed Exploitation (CISA KEV Catalog); Threat Actor Unattributed")
                                .tags(String.join(",", Arrays.asList("cisa-kev", cveId.toLowerCase(), vendor.toLowerCase().replace(" ", "-"), isRansomware ? "ransomware" : "active-exploitation")))
                                .build();

                        if (saveIfNotDuplicate(incident)) {
                            ingested++;
                        }
                    }
                }
            }
        } catch (Exception e) {
            System.err.println("CISA KEV sync skipped or offline: " + e.getMessage());
        }

        // 2. Live CISA Cybersecurity Advisories RSS (real publication dates & times)
        try {
            String cisaRss = restTemplate.getForObject("https://www.cisa.gov/cybersecurity-advisories/all.xml", String.class);
            if (cisaRss != null) {
                ingested += parseRssFeedItems(cisaRss, "CISA", 8);
            }
        } catch (Exception e) {
            System.err.println("CISA Advisories RSS sync skipped or offline: " + e.getMessage());
        }

        // 3. Live MIT News Cybersecurity RSS (real publication dates & times)
        try {
            String mitRss = restTemplate.getForObject("https://news.mit.edu/rss/topic/cyber-security", String.class);
            if (mitRss != null) {
                ingested += parseRssFeedItems(mitRss, "MIT", 6);
            }
        } catch (Exception e) {
            System.err.println("MIT Cybersecurity RSS sync skipped or offline: " + e.getMessage());
        }

        // 4. Live NIST NVD API 2.0 Recent CVEs (last 30 days, real ISO published timestamps)
        try {
            DateTimeFormatter nvdFmt = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'");
            OffsetDateTime nowUtc = OffsetDateTime.now(ZoneOffset.UTC);
            String pubStart = nowUtc.minusDays(30).format(nvdFmt);
            String pubEnd = nowUtc.format(nvdFmt);
            String nvdUrl = "https://services.nvd.nist.gov/rest/json/cves/2.0?pubStartDate=" + pubStart + "&pubEndDate=" + pubEnd + "&resultsPerPage=15";
            String nvdResp = restTemplate.getForObject(nvdUrl, String.class);
            if (nvdResp != null) {
                JsonNode root = objectMapper.readTree(nvdResp);
                JsonNode vulns = root.path("vulnerabilities");
                if (vulns.isArray()) {
                    List<JsonNode> recentVulns = new ArrayList<>();
                    vulns.forEach(recentVulns::add);
                    recentVulns.sort((a, b) -> b.path("cve").path("published").asText("").compareTo(a.path("cve").path("published").asText("")));
                    int limit = Math.min(8, recentVulns.size());
                    for (int i = 0; i < limit; i++) {
                        JsonNode wrapper = recentVulns.get(i);
                        JsonNode cve = wrapper.path("cve");
                        String cveId = cve.path("id").asText("").trim();
                        if (cveId.isEmpty()) continue;

                        String publishedStr = cve.path("published").asText("");
                        LocalDateTime publishedAt = parseIsoToLocalDateTime(publishedStr);

                        String desc = "";
                        for (JsonNode d : cve.path("descriptions")) {
                            if ("en".equalsIgnoreCase(d.path("lang").asText())) {
                                desc = d.path("value").asText("").trim();
                                break;
                            }
                        }
                        if (desc.isEmpty()) continue;

                        Double cvssScore = null;
                        String severity = "Medium";
                        JsonNode metricsV31 = cve.path("metrics").path("cvssMetricV31");
                        if (metricsV31.isArray() && metricsV31.size() > 0) {
                            JsonNode cvssData = metricsV31.get(0).path("cvssData");
                            if (cvssData.has("baseScore")) {
                                cvssScore = cvssData.path("baseScore").asDouble();
                                severity = mapCvssToSeverity(cvssScore);
                            }
                        }

                        boolean isAi = containsAiSecurityKeywords(cveId + " " + desc);
                        CyberIncident incident = CyberIncident.builder()
                                .headline(cveId + ": " + (desc.length() > 110 ? desc.substring(0, 107) + "..." : desc))
                                .summary(desc.length() > 360 ? desc.substring(0, 357) + "..." : desc)
                                .publishedAt(publishedAt)
                                .source("NIST")
                                .sourceUrl("https://nvd.nist.gov/vuln/detail/" + cveId)
                                .threatCategory(isAi ? "AI-Powered Cyberattacks" : "Critical Security Advisories")
                                .affectedOrganization("Organizations using affected software components")
                                .affectedIndustry("Cross-Sector / Enterprise & Cloud")
                                .affectedTechnology("See NIST NVD CPE Configurations")
                                .severity(severity)
                                .aiRelated(isAi)
                                .aiAttackType(isAi ? "AI/ML Software Vulnerability" : null)
                                .threatStatus("CONFIRMED_ADVISORY")
                                .cveIds(cveId)
                                .cvssScore(cvssScore)
                                .attackType("Vulnerability Advisory (NIST NVD)")
                                .attackVector("See CVSS Vector in NIST NVD")
                                .affectedSystems("Affected versions listed in NIST NVD entry " + cveId)
                                .mitreTechniques("T1190 - Exploit Public-Facing Application")
                                .defensiveActions("Review NIST NVD entry " + cveId + " and apply vendor-recommended patches.")
                                .attributionStatus("Confirmed Vulnerability Record (NIST National Vulnerability Database)")
                                .tags("nist-nvd," + cveId.toLowerCase() + (isAi ? ",ai-security" : ",cve"))
                                .build();

                        if (saveIfNotDuplicate(incident)) {
                            ingested++;
                        }
                    }
                }
            }
        } catch (Exception e) {
            System.err.println("NIST NVD sync skipped or offline: " + e.getMessage());
        }

        // 5. Ensure curated baseline entries remain available
        if (cyberIncidentRepository.count() == 0) {
            ingested += seedVerifiedBaselineIntelligence();
        }

        return ingested;
    }

    private int parseRssFeedItems(String xml, String sourceName, int maxItems) {
        int count = 0;
        Pattern itemPattern = Pattern.compile("<item>(.*?)</item>", Pattern.DOTALL);
        Pattern titlePattern = Pattern.compile("<title>(?:<!\\[CDATA\\[)?(.*?)(?:\\]\\]>)?</title>", Pattern.DOTALL);
        Pattern linkPattern = Pattern.compile("<link>(?:<!\\[CDATA\\[)?(.*?)(?:\\]\\]>)?</link>", Pattern.DOTALL);
        Pattern descPattern = Pattern.compile("<description>(?:<!\\[CDATA\\[)?(.*?)(?:\\]\\]>)?</description>", Pattern.DOTALL);
        Pattern pubDatePattern = Pattern.compile("<pubDate>(.*?)</pubDate>", Pattern.DOTALL);

        Matcher itemMatcher = itemPattern.matcher(xml);
        int processed = 0;
        while (itemMatcher.find() && processed < maxItems) {
            processed++;
            String block = itemMatcher.group(1);
            String title = cleanXmlText(extractGroup(titlePattern, block));
            String link = cleanXmlText(extractGroup(linkPattern, block));
            String desc = cleanXmlText(extractGroup(descPattern, block));
            String pubDate = cleanXmlText(extractGroup(pubDatePattern, block));

            if (title.isEmpty() || link.isEmpty()) continue;

            LocalDateTime publishedAt = parseRfc1123ToLocalDateTime(pubDate);
            String combined = (title + " " + desc).toLowerCase();
            boolean isAi = containsAiSecurityKeywords(combined);
            String category = inferCategory(combined, isAi, sourceName);
            String severity = inferSeverity(combined, sourceName);

            CyberIncident incident = CyberIncident.builder()
                    .headline(title)
                    .summary(desc.isEmpty() ? title : (desc.length() > 360 ? desc.substring(0, 357) + "..." : desc))
                    .publishedAt(publishedAt)
                    .source(sourceName)
                    .sourceUrl(link)
                    .threatCategory(category)
                    .affectedOrganization("See official " + sourceName + " publication")
                    .affectedIndustry(isAi ? "AI & Technology Ecosystem" : "Cross-Sector / Enterprise & Critical Infrastructure")
                    .affectedTechnology(isAi ? "AI / ML Systems & Applications" : "Enterprise & Network Systems")
                    .severity(severity)
                    .aiRelated(isAi)
                    .aiAttackType(isAi ? "AI Cybersecurity Research / Threat Advisory" : null)
                    .threatStatus("MIT".equals(sourceName) ? "EMERGING_THREAT" : "CONFIRMED_ADVISORY")
                    .attackType(category)
                    .attackVector("Refer to official " + sourceName + " publication")
                    .affectedSystems("Refer to official " + sourceName + " advisory details")
                    .mitreTechniques(isAi ? "ATLAS AML.T0051 - Adversarial ML / AI Security" : "Refer to official advisory")
                    .defensiveActions("Review the full " + sourceName + " publication and apply recommended mitigations.")
                    .attributionStatus("Official Publication (" + sourceName + ")")
                    .tags(sourceName.toLowerCase() + (isAi ? ",ai-security,ai-cyber" : ",advisory"))
                    .build();

            if (saveIfNotDuplicate(incident)) {
                count++;
            }
        }
        return count;
    }

    private String extractGroup(Pattern p, String text) {
        Matcher m = p.matcher(text);
        return m.find() ? m.group(1) : "";
    }

    private String cleanXmlText(String raw) {
        if (raw == null) return "";
        return raw.replaceAll("<[^>]+>", " ").replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&#39;", "'").replaceAll("\\s+", " ").trim();
    }

    private LocalDateTime parseRfc1123ToLocalDateTime(String pubDate) {
        if (pubDate != null && !pubDate.isEmpty()) {
            try {
                LocalDateTime dt = ZonedDateTime.parse(pubDate.trim(), DateTimeFormatter.RFC_1123_DATE_TIME)
                        .withZoneSameInstant(ZoneId.systemDefault())
                        .toLocalDateTime();
                if (dt.getYear() < 100) {
                    dt = dt.withYear(dt.getYear() + 2000);
                }
                return dt;
            } catch (Exception ignored) {}
        }
        return LocalDateTime.now();
    }

    private LocalDateTime parseIsoToLocalDateTime(String isoStr) {
        if (isoStr != null && !isoStr.isEmpty()) {
            try {
                return OffsetDateTime.parse(isoStr)
                        .atZoneSameInstant(ZoneId.systemDefault())
                        .toLocalDateTime();
            } catch (Exception ignored) {
                try {
                    return LocalDateTime.parse(isoStr);
                } catch (Exception ignored2) {}
            }
        }
        return LocalDateTime.now();
    }

    private boolean containsAiSecurityKeywords(String text) {
        String lower = text.toLowerCase();
        return lower.contains("artificial intelligence") || lower.contains("llm") || lower.contains("prompt injection")
                || lower.contains("machine learning") || lower.contains("deepfake") || lower.contains("generative ai")
                || lower.contains("autonomous agent") || lower.contains("model poisoning") || lower.contains("ai system")
                || lower.contains("ai model") || lower.contains(" ai ");
    }

    private String inferCategory(String lower, boolean isAi, String sourceName) {
        if (isAi) return "AI-Powered Cyberattacks";
        if (lower.contains("ransomware")) return "Ransomware Attacks";
        if (lower.contains("zero-day") || lower.contains("actively exploited")) return "Zero-Day Vulnerabilities";
        if (lower.contains("supply chain")) return "Supply Chain Attacks";
        if (lower.contains("phishing") || lower.contains("social engineering")) return "Phishing & Social Engineering";
        if (lower.contains("breach") || lower.contains("data leak") || lower.contains("exfiltrat")) return "Data Breaches & Data Leaks";
        if (lower.contains("cloud") || lower.contains("kubernetes") || lower.contains("container")) return "Cloud & Infrastructure Attacks";
        if (lower.contains("apt") || lower.contains("malware") || lower.contains("trojan")) return "Malware & Advanced Persistent Threats (APT)";
        return "MIT".equals(sourceName) ? "Latest Cyber Attack News" : "Critical Security Advisories";
    }

    private String inferSeverity(String lower, String sourceName) {
        if (lower.contains("critical") || lower.contains("emergency directive") || lower.contains("ransomware")) return "Critical";
        if (lower.contains("high") || lower.contains("exploit") || lower.contains("vulnerability")) return "High";
        return "MIT".equals(sourceName) ? "Medium" : "High";
    }

    private String mapCvssToSeverity(double score) {
        if (score >= 9.0) return "Critical";
        if (score >= 7.0) return "High";
        if (score >= 4.0) return "Medium";
        if (score > 0.0) return "Low";
        return "Informational";
    }

    public int seedVerifiedBaselineIntelligence() {
        List<CyberIncident> seeds = buildVerifiedBaselineIncidents();
        int count = 0;
        for (CyberIncident item : seeds) {
            if (saveIfNotDuplicate(item)) {
                count++;
            }
        }
        return count;
    }

    private boolean saveIfNotDuplicate(CyberIncident incident) {
        String hash = computeHash(incident.getHeadline() + "|" + incident.getSource());
        incident.setDuplicateHash(hash);
        if (cyberIncidentRepository.findFirstByDuplicateHash(hash).isPresent()) {
            return false;
        }
        cyberIncidentRepository.save(incident);
        return true;
    }

    private String computeHash(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] bytes = md.digest(input.toLowerCase().getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < 16 && i < bytes.length; i++) {
                sb.append(String.format("%02x", bytes[i]));
            }
            return sb.toString();
        } catch (Exception e) {
            return Integer.toHexString(input.hashCode());
        }
    }

    public List<Map<String, Object>> getAiThreatLandscape() {
        List<Map<String, Object>> list = new ArrayList<>();

        list.add(Map.ofEntries(
                Map.entry("id", "ai-phishing"),
                Map.entry("topic", "AI-Generated Phishing Attacks"),
                Map.entry("status", "CONFIRMED_INCIDENT"),
                Map.entry("severity", "High"),
                Map.entry("howAiChanges", "LLMs eliminate grammatical errors, localize lures in multiple languages at scale, and synthesize target-specific pretexts from public OSINT."),
                Map.entry("evidenceSource", "CISA / MIT Technology Review / CERT-In Phishing Advisories"),
                Map.entry("targetSystems", "Corporate Email Gateways, Enterprise Identity Providers, Workforce Endpoints"),
                Map.entry("mitreRef", "T1566 - Phishing | T1598 - Phishing for Information"),
                Map.entry("defensiveActions", List.of(
                        "Enforce phishing-resistant MFA (FIDO2 / WebAuthn passkeys).",
                        "Deploy DMARC, DKIM, and SPF enforcement with behavioral email anomaly inspection.",
                        "Conduct updated social engineering drills focused on fluent AI-authored pretexts."
                ))
        ));

        list.add(Map.ofEntries(
                Map.entry("id", "deepfake-fraud"),
                Map.entry("topic", "Deepfake-Based Fraud"),
                Map.entry("status", "CONFIRMED_INCIDENT"),
                Map.entry("severity", "High"),
                Map.entry("howAiChanges", "Real-time voice cloning and synthetic video impersonation bypass traditional voice/video verification during wire transfers and executive approvals."),
                Map.entry("evidenceSource", "CERT-In / CISA & Law Enforcement Fraud Advisories"),
                Map.entry("targetSystems", "Finance & Treasury Workflows, Helpdesk Identity Verification, Video Conferencing"),
                Map.entry("mitreRef", "T1656 - Impersonation"),
                Map.entry("defensiveActions", List.of(
                        "Require out-of-band cryptographic or multi-party callback verification for financial approvals and credential resets.",
                        "Establish internal safe-word or hardware-token challenge protocols for executive requests."
                ))
        ));

        list.add(Map.ofEntries(
                Map.entry("id", "ai-social-engineering"),
                Map.entry("topic", "AI-Assisted Social Engineering"),
                Map.entry("status", "CONFIRMED_INCIDENT"),
                Map.entry("severity", "High"),
                Map.entry("howAiChanges", "Automated persona synthesis and conversational bots maintain sustained multi-turn trust-building across LinkedIn, Slack, Teams, and messaging apps."),
                Map.entry("evidenceSource", "MIT Research / CISA Workforce Security Guidance"),
                Map.entry("targetSystems", "Enterprise Collaboration Tools, Developer Ecosystems, HR Onboarding"),
                Map.entry("mitreRef", "T1598 - Phishing for Information | T1566.003 - Spearphishing via Service"),
                Map.entry("defensiveActions", List.of(
                        "Verify external collaborator identities via signed corporate directories.",
                        "Restrict unverified external file shares and untrusted script execution."
                ))
        ));

        list.add(Map.ofEntries(
                Map.entry("id", "automated-vuln-exploitation"),
                Map.entry("topic", "Automated Vulnerability Exploitation"),
                Map.entry("status", "EMERGING_THREAT"),
                Map.entry("severity", "Critical"),
                Map.entry("howAiChanges", "LLM-guided agents compress patch-to-exploit timelines by automatically parsing CVE advisories, diffing patches, and chaining multi-step exploit payloads."),
                Map.entry("evidenceSource", "MIT CSAIL & DARPA AI Cyber Challenge (AIxCC) Research"),
                Map.entry("targetSystems", "Internet-Facing Appliances, Web Applications, CI/CD & Open-Source Dependencies"),
                Map.entry("mitreRef", "T1190 - Exploit Public-Facing Application | T1595 - Active Scanning"),
                Map.entry("defensiveActions", List.of(
                        "Prioritize rapid patching of CISA KEV vulnerabilities within SLA windows.",
                        "Adopt automated virtual patching (WAF rules) and AI-assisted defensive code auditing."
                ))
        ));

        list.add(Map.ofEntries(
                Map.entry("id", "ai-powered-malware"),
                Map.entry("topic", "AI-Powered Malware"),
                Map.entry("status", "EMERGING_THREAT"),
                Map.entry("severity", "High"),
                Map.entry("howAiChanges", "Adversaries experiment with LLMs for polymorphic script obfuscation, dynamic payload generation, and automated post-exploitation reconnaissance."),
                Map.entry("evidenceSource", "CISA & NIST Adversarial ML / Security Threat Assessments"),
                Map.entry("targetSystems", "Windows/Linux Endpoints, Cloud Workloads, EDR Telemetry Pipelines"),
                Map.entry("mitreRef", "T1027 - Obfuscated Files or Information | T1059 - Command & Scripting Interpreter"),
                Map.entry("defensiveActions", List.of(
                        "Shift from static signature detection to behavioral EDR and process-tree telemetry.",
                        "Enforce application allowlisting and least-privilege execution policies."
                ))
        ));

        list.add(Map.ofEntries(
                Map.entry("id", "llm-prompt-injection"),
                Map.entry("topic", "LLM and Prompt Injection Attacks"),
                Map.entry("status", "CONFIRMED_INCIDENT"),
                Map.entry("severity", "Critical"),
                Map.entry("howAiChanges", "Direct and indirect prompt injections embed adversarial instructions inside retrieved web pages, emails, or RAG documents to override system prompts."),
                Map.entry("evidenceSource", "NIST AI 100-2e2023 / OWASP Top 10 for LLM Applications (LLM01)"),
                Map.entry("targetSystems", "Enterprise RAG Copilots, Customer Support Bots, Email/Document Summarizers"),
                Map.entry("mitreRef", "ATLAS AML.T0051 - LLM Prompt Injection"),
                Map.entry("defensiveActions", List.of(
                        "Enforce strict separation between trusted system instructions and untrusted retrieved data.",
                        "Apply output sanitization and human-in-the-loop approval for privileged actions."
                ))
        ));

        list.add(Map.ofEntries(
                Map.entry("id", "ai-agent-vulnerabilities"),
                Map.entry("topic", "AI Agent Security Vulnerabilities"),
                Map.entry("status", "EMERGING_THREAT"),
                Map.entry("severity", "Critical"),
                Map.entry("howAiChanges", "Tool-enabled AI agents inherit broad API tokens, shell access, or database permissions; compromised tool outputs can trigger confused-deputy execution."),
                Map.entry("evidenceSource", "NIST AI RMF Generative AI Profile / OWASP LLM06 Excessive Agency"),
                Map.entry("targetSystems", "MCP Servers, Function-Calling Orchestrators, IDE Coding Agents"),
                Map.entry("mitreRef", "ATLAS AML.T0051 | T1059 - Command & Scripting Interpreter"),
                Map.entry("defensiveActions", List.of(
                        "Scope agent tool credentials to minimum required permissions with explicit sandbox isolation.",
                        "Require explicit user confirmation before executing destructive or external-egress actions."
                ))
        ));

        list.add(Map.ofEntries(
                Map.entry("id", "model-poisoning"),
                Map.entry("topic", "Model Poisoning"),
                Map.entry("status", "THEORETICAL_RISK"),
                Map.entry("severity", "High"),
                Map.entry("howAiChanges", "Attackers corrupt pre-training datasets, RLHF feedback, or LoRA fine-tuning weights to implant latent backdoors triggered by specific phrases."),
                Map.entry("evidenceSource", "NIST AI 100-2e2023 (Data & Model Poisoning Taxonomy) / MIT CSAIL"),
                Map.entry("targetSystems", "Foundation Model Training Pipelines, Hugging Face / Open-Weight Repositories"),
                Map.entry("mitreRef", "ATLAS AML.T0020 - Poison Training Data | AML.T0018 - Backdoor ML Model"),
                Map.entry("defensiveActions", List.of(
                        "Verify cryptographic checksums and provenance (Model Cards / SLSA) for third-party weights.",
                        "Use safe serialization formats (Safetensors instead of Python Pickle) and curate training data."
                ))
        ));

        list.add(Map.ofEntries(
                Map.entry("id", "ai-data-exfiltration"),
                Map.entry("topic", "Data Exfiltration Through AI Systems"),
                Map.entry("status", "CONFIRMED_INCIDENT"),
                Map.entry("severity", "High"),
                Map.entry("howAiChanges", "Sensitive data leaks via unapproved Shadow AI usage, insecure vector store permissions, or indirect prompt injection rendering markdown tracking URLs."),
                Map.entry("evidenceSource", "CISA AI Data Security Guidance / NIST AI 100-2e2023"),
                Map.entry("targetSystems", "Vector Databases, Enterprise Knowledge Copilots, LLM API Gateways"),
                Map.entry("mitreRef", "ATLAS AML.T0024 - Exfiltration via ML Inference API | T1567 - Exfiltration Over Web Service"),
                Map.entry("defensiveActions", List.of(
                        "Enforce document-level ACLs inside vector database retrieval queries.",
                        "Disable untrusted external image/link rendering in LLM chat outputs and enforce egress DLP."
                ))
        ));

        list.add(Map.ofEntries(
                Map.entry("id", "ai-infrastructure-attacks"),
                Map.entry("topic", "AI Infrastructure Attacks"),
                Map.entry("status", "CONFIRMED_INCIDENT"),
                Map.entry("severity", "Critical"),
                Map.entry("howAiChanges", "Exposed ML orchestration platforms (Ray, MLflow, Jupyter, Triton, Kubernetes GPU nodes) allow attackers to steal proprietary weights or hijack GPU compute."),
                Map.entry("evidenceSource", "CISA Joint Guidance on Deploying AI Systems Securely / NIST NVD"),
                Map.entry("targetSystems", "Ray Clusters, MLflow Tracking Servers, GPU Kubernetes Clusters, Inference Endpoints"),
                Map.entry("mitreRef", "T1190 - Exploit Public-Facing Application | T1496 - Resource Hijacking"),
                Map.entry("defensiveActions", List.of(
                        "Never expose ML orchestration dashboards (Ray, MLflow, Jupyter) to the public internet without zero-trust auth.",
                        "Isolate GPU inference clusters with network policies, mTLS, and container runtime security."
                ))
        ));

        list.add(Map.ofEntries(
                Map.entry("id", "autonomous-agent-attacks"),
                Map.entry("topic", "Attacks Targeting Autonomous Agents"),
                Map.entry("status", "THEORETICAL_RISK"),
                Map.entry("severity", "High"),
                Map.entry("howAiChanges", "Multi-agent swarms face cascading memory poisoning, inter-agent trust spoofing, and goal hijacking where one compromised agent subverts downstream agents."),
                Map.entry("evidenceSource", "MIT CSAIL & NIST Adversarial Machine Learning Research"),
                Map.entry("targetSystems", "Multi-Agent Orchestrators, Persistent Agent Memory Stores, Autonomous Workflows"),
                Map.entry("mitreRef", "ATLAS AML.T0054 - LLM Meta Prompt Extraction | AML.T0051"),
                Map.entry("defensiveActions", List.of(
                        "Sign and validate inter-agent messages with strict schema boundaries.",
                        "Maintain immutable audit logs and anomaly circuit-breakers for autonomous loop iterations."
                ))
        ));

        return list;
    }

    private List<CyberIncident> buildVerifiedBaselineIncidents() {
        List<CyberIncident> list = new ArrayList<>();

        list.add(CyberIncident.builder()
                .headline("XZ Utils Backdoor Compromise in Open-Source Compression Library (CVE-2024-3094)")
                .summary("Malicious obfuscated code was inserted into upstream XZ Utils tarballs (versions 5.6.0 and 5.6.1), intercepting SSH authentication via systemd/liblzma on affected Linux distributions.")
                .publishedAt(LocalDateTime.of(2024, 3, 29, 17, 45))
                .source("CISA")
                .sourceUrl("https://www.cisa.gov/news-events/alerts/2024/03/29/reported-supply-chain-compromise-affecting-xz-utils-data-compression-library-cve-2024-3094")
                .threatCategory("Supply Chain Attacks")
                .affectedOrganization("Linux Distribution Maintainers & Downstream Enterprises")
                .affectedIndustry("Technology & Open-Source Software Ecosystem")
                .affectedTechnology("XZ Utils (5.6.0, 5.6.1) / OpenSSH / systemd")
                .severity("Critical")
                .aiRelated(false)
                .threatStatus("CONFIRMED_INCIDENT")
                .cveIds("CVE-2024-3094")
                .cvssScore(10.0)
                .attackType("Software Supply Chain Backdoor")
                .attackVector("Compromised Upstream Maintainer Release Tarballs")
                .affectedSystems("Linux systems running XZ Utils 5.6.0 or 5.6.1 linked to OpenSSH via libsystemd")
                .iocs("Malicious test-file payloads inside release tarballs 5.6.0 and 5.6.1 (SHA-256 package hashes tracked by distro advisories)")
                .mitreTechniques("T1195.002 - Compromise Software Supply Chain")
                .defensiveActions("Downgrade XZ Utils to uncompromised version 5.4.x or verified patched release.|Audit Linux build pipelines and verify package checksums against distribution security advisories.")
                .attributionStatus("Confirmed Incident (CISA Alert / NIST NVD); Long-term Maintainer Account Takeover — Nation-State Attribution Unconfirmed")
                .tags("supply-chain,xz-utils,openssh,cve-2024-3094,linux,cisa")
                .build());

        list.add(CyberIncident.builder()
                .headline("Palo Alto Networks PAN-OS GlobalProtect Command Injection Zero-Day (CVE-2024-3400)")
                .summary("Unauthenticated arbitrary file creation and root command injection vulnerability in PAN-OS GlobalProtect gateway feature actively exploited in the wild and added to CISA KEV.")
                .publishedAt(LocalDateTime.of(2024, 4, 12, 16, 0))
                .source("CISA")
                .sourceUrl("https://nvd.nist.gov/vuln/detail/CVE-2024-3400")
                .threatCategory("Zero-Day Vulnerabilities")
                .affectedOrganization("Enterprise & Government Network Perimeter Deployments")
                .affectedIndustry("Government, Financial Services & Enterprise IT")
                .affectedTechnology("Palo Alto Networks PAN-OS (10.2, 11.0, 11.1)")
                .severity("Critical")
                .aiRelated(false)
                .threatStatus("CONFIRMED_INCIDENT")
                .cveIds("CVE-2024-3400")
                .cvssScore(10.0)
                .attackType("Zero-Day Remote Code Execution")
                .attackVector("Network — GlobalProtect Gateway Telemetry & Session Handling")
                .affectedSystems("PAN-OS 10.2, 11.0, and 11.1 firewalls with GlobalProtect gateway and device telemetry enabled")
                .iocs("Refer to Palo Alto Networks Unit 42 & CISA advisory for verified telemetry file path artifacts; no public IP list reproduced without live feed")
                .mitreTechniques("T1190 - Exploit Public-Facing Application|T1059.004 - Unix Shell")
                .defensiveActions("Apply Palo Alto Networks PAN-OS hotfix releases immediately.|Enable Threat ID 95187 mitigation and inspect firewall tech-support logs for unauthorized cron/python artifacts.")
                .attributionStatus("Confirmed Active Exploitation (CISA KEV); Tracked Activity (Attribution Publicly Unconfirmed)")
                .tags("zero-day,pan-os,firewall,rce,cve-2024-3400,cisa-kev")
                .build());

        list.add(CyberIncident.builder()
                .headline("NIST AI 100-2e2023: Adversarial Machine Learning Taxonomy & Emerging Threat Landscape")
                .summary("NIST formalizes attack classifications against predictive and generative AI systems—including direct/indirect prompt injection, data poisoning, evasion, and privacy leakage.")
                .publishedAt(LocalDate.of(2024, 1, 4).atStartOfDay())
                .source("NIST")
                .sourceUrl("https://csrc.nist.gov/pubs/ai/100/2/e2023/final")
                .threatCategory("AI-Powered Cyberattacks")
                .affectedOrganization("AI Model Providers, Enterprise LLM & ML Engineering Teams")
                .affectedIndustry("AI & Research Labs, Cloud & Enterprise Software")
                .affectedTechnology("Large Language Models (LLMs), Generative AI, ML Training Pipelines")
                .severity("High")
                .aiRelated(true)
                .aiAttackType("Prompt Injection, Data Poisoning & Model Evasion")
                .threatStatus("EMERGING_THREAT")
                .attackType("Adversarial Machine Learning Attacks")
                .attackVector("Untrusted Prompts, Poisoned Training Corpora, Inference API Probing")
                .affectedSystems("Enterprise RAG Systems, Autonomous Copilots, Foundation Model Training Pipelines")
                .mitreTechniques("ATLAS AML.T0051 - LLM Prompt Injection|ATLAS AML.T0020 - Poison Training Data")
                .defensiveActions("Implement input/output guardrails and privilege separation for LLM tool execution.|Validate training data provenance and monitor inference endpoints for extraction queries.")
                .attributionStatus("Authoritative Standards Taxonomy (NIST CSRC)")
                .tags("nist,ai-security,prompt-injection,model-poisoning,adversarial-ml")
                .build());

        list.add(CyberIncident.builder()
                .headline("runc Container Escape Vulnerability ('Leaky Vessels' / CVE-2024-21626)")
                .summary("File descriptor leak in runc allowed malicious container images or exec sessions to escape container isolation and access host filesystem namespaces.")
                .publishedAt(LocalDate.of(2024, 1, 31).atStartOfDay())
                .source("NIST")
                .sourceUrl("https://nvd.nist.gov/vuln/detail/CVE-2024-21626")
                .threatCategory("Cloud & Infrastructure Attacks")
                .affectedOrganization("Cloud-Native Kubernetes & Container Infrastructure Operators")
                .affectedIndustry("Technology & Cloud Infrastructure")
                .affectedTechnology("Docker, Kubernetes, containerd, runc")
                .severity("High")
                .aiRelated(false)
                .threatStatus("CONFIRMED_ADVISORY")
                .cveIds("CVE-2024-21626")
                .cvssScore(8.6)
                .attackType("Container Escape / Privilege Escalation")
                .attackVector("Malicious Container Image WORKDIR or runc exec Working Directory")
                .affectedSystems("runc <= 1.1.11, Docker Engine, containerd, and managed Kubernetes nodes")
                .mitreTechniques("T1611 - Escape to Host")
                .defensiveActions("Upgrade runc to >= 1.1.12 and update containerd/Docker Engine across cluster nodes.|Enforce admission controllers and disallow untrusted container images in multi-tenant clusters.")
                .attributionStatus("Confirmed Vulnerability Advisory (NIST NVD / OpenContainers)")
                .tags("cloud,kubernetes,docker,runc,container-escape,cve-2024-21626,nist")
                .build());

        list.add(CyberIncident.builder()
                .headline("CERT-In Vulnerability Note on OpenSSH 'regreSSHion' Unauthenticated RCE (CVE-2024-6387)")
                .summary("Signal handler race condition in OpenSSH server (sshd) on glibc-based Linux systems enables unauthenticated remote code execution as root.")
                .publishedAt(LocalDateTime.of(2024, 7, 2, 11, 15))
                .source("CERT-In")
                .sourceUrl("https://nvd.nist.gov/vuln/detail/CVE-2024-6387")
                .threatCategory("Critical Security Advisories")
                .affectedOrganization("Linux Server Administrators & Cloud Infrastructure Operators")
                .affectedIndustry("Cross-Sector / Telecom, Cloud & Government")
                .affectedTechnology("OpenSSH (8.5p1 through 9.7p1) on glibc Linux")
                .severity("High")
                .aiRelated(false)
                .threatStatus("CONFIRMED_ADVISORY")
                .cveIds("CVE-2024-6387")
                .cvssScore(8.1)
                .attackType("Remote Code Execution (Signal Handler Race Condition)")
                .attackVector("Network — Unauthenticated SSH LoginGraceTime Timeout Race")
                .affectedSystems("glibc-based Linux hosts running OpenSSH 8.5p1 to 9.7p1")
                .mitreTechniques("T1190 - Exploit Public-Facing Application")
                .defensiveActions("Patch OpenSSH to 9.8p1 or vendor-backported fixes immediately.|Set LoginGraceTime 0 as temporary mitigation and restrict SSH port 22 via VPN/allowlists.")
                .attributionStatus("Confirmed Advisory (CERT-In / NIST NVD / Qualys Research)")
                .tags("cert-in,openssh,regresshion,linux,cve-2024-6387,advisory")
                .build());

        list.add(CyberIncident.builder()
                .headline("CISA Emergency Directive 24-01: Active Exploitation of Ivanti Connect Secure Zero-Days")
                .summary("Authentication bypass (CVE-2023-46805) chained with command injection (CVE-2024-21887) in Ivanti Connect Secure and Policy Secure VPN appliances.")
                .publishedAt(LocalDate.of(2024, 1, 19).atStartOfDay())
                .source("CISA")
                .sourceUrl("https://www.cisa.gov/news-events/directives/ed-24-01-mitigate-ivanti-connect-secure-and-ivanti-policy-secure-vulnerabilities")
                .threatCategory("Zero-Day Vulnerabilities")
                .affectedOrganization("Federal Civilian Agencies & Enterprise VPN Environments")
                .affectedIndustry("Government & Critical Infrastructure")
                .affectedTechnology("Ivanti Connect Secure & Ivanti Policy Secure")
                .severity("Critical")
                .aiRelated(false)
                .threatStatus("CONFIRMED_INCIDENT")
                .cveIds("CVE-2023-46805, CVE-2024-21887")
                .cvssScore(9.1)
                .attackType("Chained Authentication Bypass & Command Injection")
                .attackVector("Internet-Facing VPN Appliance Web Management & Client Endpoints")
                .affectedSystems("Ivanti Connect Secure (9.x, 22.x) and Ivanti Policy Secure appliances")
                .mitreTechniques("T1190 - Exploit Public-Facing Application|T1505.003 - Web Shell")
                .defensiveActions("Apply vendor patches, run external Integrity Checker Tool (ICT), and factory-reset compromised appliances.|Revoke and rotate all exposed certificates, LDAP/AD service credentials, and API keys.")
                .attributionStatus("Confirmed Active Exploitation (CISA Emergency Directive 24-01)")
                .tags("cisa,ivanti,vpn,zero-day,cve-2024-21887,cve-2023-46805")
                .build());

        list.add(CyberIncident.builder()
                .headline("CISA Joint Advisory: ALPHV/BlackCat Ransomware Operations & Healthcare Sector Impact")
                .summary("CISA and FBI highlight escalated ALPHV/BlackCat ransomware-as-a-service attacks utilizing compromised credentials and remote access tools to exfiltrate data and encrypt critical networks.")
                .publishedAt(LocalDate.of(2024, 2, 27).atStartOfDay())
                .source("CISA")
                .sourceUrl("https://www.cisa.gov/news-events/cybersecurity-advisories/aa23-353a")
                .threatCategory("Ransomware Attacks")
                .affectedOrganization("Healthcare Networks & Critical Infrastructure Organizations (incl. Change Healthcare)")
                .affectedIndustry("Healthcare & Public Health")
                .affectedTechnology("Enterprise Active Directory, Citrix/VPN Gateways, Windows Servers")
                .severity("Critical")
                .aiRelated(false)
                .threatStatus("CONFIRMED_INCIDENT")
                .attackType("Double-Extortion Ransomware & Data Exfiltration")
                .attackVector("Compromised Credentials Without MFA & Vulnerable Edge Appliances")
                .affectedSystems("On-premises Active Directory domains, virtualization hosts, and healthcare billing platforms")
                .mitreTechniques("T1078 - Valid Accounts|T1486 - Data Encrypted for Impact|T1567 - Exfiltration Over Web Service")
                .defensiveActions("Enforce phishing-resistant MFA on all remote access, VPN, and privileged accounts.|Maintain offline immutable backups and segment critical clinical/billing networks.")
                .attributionStatus("Confirmed Ransomware Campaign (CISA/FBI Joint Advisory AA23-353A)")
                .tags("ransomware,healthcare,cisa,blackcat,alphv,extortion")
                .build());

        list.add(CyberIncident.builder()
                .headline("Snowflake Customer Environments Targeted via Infostealer Credential Reuse")
                .summary("Threat actors accessed multiple enterprise Snowflake cloud data warehouse tenants using valid credentials previously harvested by infostealer malware where MFA was not enforced.")
                .publishedAt(LocalDate.of(2024, 6, 10).atStartOfDay())
                .source("CISA")
                .sourceUrl("https://www.cisa.gov/news-events/cybersecurity-advisories")
                .threatCategory("Data Breaches & Data Leaks")
                .affectedOrganization("Multiple Enterprise Snowflake Customers (Publicly Disclosed Tenants)")
                .affectedIndustry("Financial Services, Telecom, Retail & Aviation")
                .affectedTechnology("Snowflake Cloud Data Platform")
                .severity("Critical")
                .aiRelated(false)
                .threatStatus("CONFIRMED_INCIDENT")
                .attackType("Cloud Data Exfiltration via Stolen Credentials")
                .attackVector("Single-Factor Credential Reuse from Commodity Infostealers")
                .affectedSystems("Cloud data warehouse accounts lacking MFA and IP network allowlisting")
                .mitreTechniques("T1078 - Valid Accounts|T1530 - Data from Cloud Storage")
                .defensiveActions("Mandate MFA and network IP allowlists on all Snowflake and cloud data accounts.|Rotate potentially exposed static credentials and audit Snowflake query/login history.")
                .attributionStatus("Confirmed Incident (Joint Vendor & Threat Intel Investigation; Tracked as UNC5537)")
                .tags("data-breach,cloud,snowflake,mfa,credential-reuse,infostealer")
                .build());

        list.add(CyberIncident.builder()
                .headline("CISA Joint Advisory AA24-038A: Living-off-the-Land APT Persistence in Critical Infrastructure")
                .summary("CISA, NSA, and FBI warn of Volt Typhoon APT pre-positioning inside communications, energy, transportation, and water networks using native OS administration tools.")
                .publishedAt(LocalDate.of(2024, 2, 7).atStartOfDay())
                .source("CISA")
                .sourceUrl("https://www.cisa.gov/news-events/cybersecurity-advisories/aa24-038a")
                .threatCategory("Malware & Advanced Persistent Threats (APT)")
                .affectedOrganization("Critical Infrastructure Utilities & Network Operators")
                .affectedIndustry("Energy, Water, Communications & Transportation")
                .affectedTechnology("SOHO Routers, Edge Appliances, Active Directory, PowerShell / WMI")
                .severity("Critical")
                .aiRelated(false)
                .threatStatus("CONFIRMED_INCIDENT")
                .attackType("Living-off-the-Land (LOTL) APT Pre-Positioning")
                .attackVector("Exploited Network Edge Devices & Compromised Administrative Credentials")
                .affectedSystems("IT/OT boundary firewalls, Windows Domain Controllers, and unpatched edge routers")
                .mitreTechniques("T1078 - Valid Accounts|T1021 - Remote Services|T1047 - Windows Management Instrumentation")
                .defensiveActions("Hunt for anomalous native admin command sequences (ntdsutil, netsh, PowerShell) and centralize logs.|Replace end-of-life edge routers and isolate OT networks from IT administration paths.")
                .attributionStatus("Confirmed APT Activity (CISA / NSA / FBI Advisory AA24-038A)")
                .tags("apt,living-off-the-land,critical-infrastructure,cisa,volt-typhoon")
                .build());

        list.add(CyberIncident.builder()
                .headline("MIT CSAIL & MIT Technology Review: AI-Driven Phishing & Agent Prompt Hijacking Risks")
                .summary("MIT cybersecurity researchers analyze how generative AI lowers the barrier to convincing spearphishing while introducing indirect prompt injection hazards in autonomous web/email agents.")
                .publishedAt(LocalDate.of(2025, 3, 14).atStartOfDay())
                .source("MIT")
                .sourceUrl("https://news.mit.edu/topic/cyber-security")
                .threatCategory("AI-Powered Cyberattacks")
                .affectedOrganization("Enterprise AI Adopters & Research Organizations")
                .affectedIndustry("Technology, Finance & Higher Education")
                .affectedTechnology("LLM Email Assistants, Autonomous Browser Agents, Enterprise RAG")
                .severity("High")
                .aiRelated(true)
                .aiAttackType("AI-Generated Phishing & Autonomous Agent Hijacking")
                .threatStatus("EMERGING_THREAT")
                .attackType("AI-Assisted Social Engineering & Indirect Prompt Injection")
                .attackVector("LLM-Crafted Lures & Untrusted External Web/Document Content")
                .affectedSystems("Corporate email workflows and tool-calling LLM agent environments")
                .mitreTechniques("T1566 - Phishing|ATLAS AML.T0051 - LLM Prompt Injection")
                .defensiveActions("Require human approval gates for autonomous agent tool calls with external side effects.|Deploy phishing-resistant authentication (FIDO2) to neutralize credential harvesting.")
                .attributionStatus("Verified Academic & Industry Research (MIT)")
                .tags("mit,ai-phishing,autonomous-agents,prompt-injection,research")
                .build());

        list.add(CyberIncident.builder()
                .headline("CERT-In Advisory: Deepfake Voice/Video Impersonation & AI-Assisted Executive Fraud")
                .summary("CERT-In cautions Indian enterprises and financial institutions regarding synthetic audio/video impersonation used to authorize fraudulent transfers and bypass identity checks.")
                .publishedAt(LocalDate.of(2025, 2, 18).atStartOfDay())
                .source("CERT-In")
                .sourceUrl("https://www.cert-in.org.in/")
                .threatCategory("Phishing & Social Engineering")
                .affectedOrganization("Financial Institutions, FinTech & Corporate Treasury Teams")
                .affectedIndustry("Financial Services & Enterprise IT")
                .affectedTechnology("Voice/Video Conferencing, Corporate Identity Verification")
                .severity("High")
                .aiRelated(true)
                .aiAttackType("Deepfake-Based Fraud & AI Social Engineering")
                .threatStatus("CONFIRMED_ADVISORY")
                .attackType("Synthetic Media Impersonation / Business Email & Voice Compromise")
                .attackVector("AI Voice Cloning & Real-Time Video Synthesis in Fraudulent Approvals")
                .affectedSystems("Treasury authorization workflows and IT helpdesk verification procedures")
                .mitreTechniques("T1656 - Impersonation|T1566 - Phishing")
                .defensiveActions("Enforce multi-channel cryptographic verification before high-value transfers or password resets.|Train finance and helpdesk personnel on synthetic media indicators and verification protocols.")
                .attributionStatus("Confirmed Official Advisory (CERT-In)")
                .tags("cert-in,deepfake,social-engineering,phishing,ai-fraud,fintech")
                .build());

        list.add(CyberIncident.builder()
                .headline("CISA Joint Guidance: Deploying AI Systems Securely & Defending ML Infrastructure")
                .summary("CISA and international cybersecurity partners issue operational guidance to harden AI infrastructure, secure model weights, and prevent unauthorized access to GPU training/inference clusters.")
                .publishedAt(LocalDate.of(2024, 4, 15).atStartOfDay())
                .source("CISA")
                .sourceUrl("https://www.cisa.gov/ai")
                .threatCategory("Cloud & Infrastructure Attacks")
                .affectedOrganization("Cloud AI Platforms, Model Hosting Providers & Enterprise ML Teams")
                .affectedIndustry("Technology, Cloud & AI Infrastructure")
                .affectedTechnology("Kubernetes GPU Clusters, Ray, MLflow, Inference APIs")
                .severity("High")
                .aiRelated(true)
                .aiAttackType("AI Infrastructure Attacks & Model Weight Theft")
                .threatStatus("CONFIRMED_ADVISORY")
                .attackType("AI Infrastructure Exploitation & Misconfiguration")
                .attackVector("Unauthenticated ML Orchestration APIs, Exposed Model Registries & Supply Chain")
                .affectedSystems("ML training clusters, vector databases, and public inference API gateways")
                .mitreTechniques("T1190 - Exploit Public-Facing Application|T1552 - Unsecured Credentials")
                .defensiveActions("Restrict ML orchestration endpoints behind zero-trust identity proxies and private VPCs.|Use cryptographic model signing, audit logs, and strict container isolation.")
                .attributionStatus("Confirmed Official Cybersecurity Guidance (CISA & International Partners)")
                .tags("cisa,ai-infrastructure,cloud-security,mlops,guidance")
                .build());

        list.add(CyberIncident.builder()
                .headline("MOVEit Transfer SQL Injection Mass Exploitation Campaign (CVE-2023-34362)")
                .summary("Zero-day SQL injection flaw in Progress MOVEit Transfer web application exploited at scale to deploy the LEMURLOOT web shell and exfiltrate sensitive organizational files.")
                .publishedAt(LocalDate.of(2023, 6, 7).atStartOfDay())
                .source("CISA")
                .sourceUrl("https://www.cisa.gov/news-events/cybersecurity-advisories/aa23-158a")
                .threatCategory("Latest Cyber Attack News")
                .affectedOrganization("Hundreds of Global Enterprises, Government & Education Institutions")
                .affectedIndustry("Cross-Sector / Finance, Education & Government")
                .affectedTechnology("Progress MOVEit Transfer")
                .severity("Critical")
                .aiRelated(false)
                .threatStatus("CONFIRMED_INCIDENT")
                .cveIds("CVE-2023-34362")
                .cvssScore(9.8)
                .attackType("SQL Injection & Mass Data Exfiltration")
                .attackVector("Public-Facing Managed File Transfer HTTPS Endpoint")
                .affectedSystems("Unpatched Progress MOVEit Transfer servers")
                .iocs("Web shell artifact human2.aspx documented in CISA Advisory AA23-158A")
                .mitreTechniques("T1190 - Exploit Public-Facing Application|T1505.003 - Web Shell")
                .defensiveActions("Apply Progress MOVEit Transfer security patches and rotate machine keys.|Inspect web root directories for unauthorized .aspx files and audit egress logs.")
                .attributionStatus("Confirmed Incident (CISA Advisory AA23-158A; Attributed to Cl0p Ransomware Group)")
                .tags("moveit,sql-injection,data-breach,cl0p,cisa,cve-2023-34362")
                .build());

        return list;
    }
}
