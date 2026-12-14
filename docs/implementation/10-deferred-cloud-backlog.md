# Deferred cloud backlog

Keep `server/`, Android cloud integration, local synthetic tooling and audit evidence for future work. The signed offline pilot requires proof of isolation even though those sources remain. [Server handoff](../../server/README.md) · [Approved pilot scope](01-approved-pilot-scope.md)

| Dependency order | Findings retained | Evidence needed if approved |
| --- | --- | --- |
| [M8-02](prompts/M8-02.md) format parity | DI-03 / C5 / D5 / E4. Current Android bytes fail exact-key validation, while the historical fixture and 26 historical server tests use a different input contract. | Current and legacy Android exact-byte upload/acknowledgement/download/restore with approved `RFC-02` Option C (V2 writer, V1/V2 reader) and `O5-A` capacity limits, plus data preservation. Rejected uploads preserve acknowledged bytes. Wait for M0-01A, M1-03, M1-05, M2-01B, and O9. |
| [M8-03](prompts/M8-03.md) account deletion | BR-02 / D cloud lifecycle / DI-03. Older operational backups can resurrect data without durable reconciliation. | Separate scoped local erase and remote deletion, session revocation, bounded and authorized lifecycle, deletion replay before service reopen. Requires M8-02 and approved deletion contract. |
| [M8-04](prompts/M8-04.md) operated recovery | BR-02 / D cloud gates / A/P0.1. Loopback synthetic use establishes neither custody nor real-world reachability. | Approved staging, provider/budget, consent, TLS, lifecycle, off-host encrypted restore, staff and physical replacement on two networks. Requires M8-03 and applicable authorizations. |

If public O2 retains the historical cloud promise, complete this chain and G-C before the first cloud release or real-data exposure, and rerun affected candidate behavior, Android physical and performance gates on the enabled artifact. The prior Android implementation is explicit last-acknowledged recovery. Accounts, hosted operations and transport need their own approval. [Architecture](../architecture/ADR/0004-cloud-recovery-security.md) · [Deletion proposal](../architecture/M6_ACCOUNT_DELETION.md) · [Audit reconciliation](../pre-launch-audit/final/02-consolidated-findings.md)
