function ratingInputs(e) {
    return `<div class="score-inputs">${["personal", "general"].map(k => `<label class="score-${k}">${titleCase(k)}<input class="score-input" type="number" step="0.1" min="0" max="10" inputmode="decimal" placeholder="—" aria-label="${esc(e.title)} ${k} score" data-rating="${k}" data-id="${e.id}" data-original="${e[k] ?? ""}" value="${e[k] ?? ""}"></label>`).join("")}</div>`;
}
function journalPanels(e) {
    return `<div class="dual"><section class="panel"><h2>Scores</h2><p class="sub">${e.kind === "SONG" ? "Replay desire and quality in the album." : "Full-album replay desire and overall quality."}</p><div class="stack"><div>${ratingInputs(e)}</div>${field("reason", "Reason for the next score change (optional)", "", "maxlength=1000 id=rating-reason")}</div></section>
     <section class="panel"><h2>Review</h2><form id="review-form"><textarea aria-label="Main review" name="review" maxlength="30000" placeholder="Write your review…">${esc(e.review)}</textarea><button>Save review</button></form></section></div>
     <div class="dual"><section class="panel"><div class="spread"><h2>Impressions</h2>${button("Add impression", "note", e.id)}</div>${e.impressions.length ? [...e.impressions].sort((a, b) => b.notedOn.localeCompare(a.notedOn)).map(n => `<div class="note"><small>${fmtDate(n.notedOn)}</small><p>${esc(n.body)}</p></div>`).join("") : empty("No impressions yet.")}</section>
     <section class="panel"><h2>Rating evolution</h2><div id="entry-chart">${evolution(e)}</div></section></div>
     <section class="panel"><h2>Rating history</h2><div id="entry-history">${historyRows(e.history.map(h => ({...h,entry: e})))}</div></section>`;
}
function historyRows(rows) {
    if (!rows.length)
        return empty("Changes appear here when you save a score.");
    return [...rows].reverse().sort((a, b) => b.changedAt.localeCompare(a.changedAt)).map(h => `<div class="list-item"><div class="grow"><a href="${linkTo(h.entry)}"><b>${esc(labelOf(h.entry))}</b></a><small>${fmtDate(h.changedAt)} · ${esc(ancestor(h.entry, "ARTIST")?.title)} · ${esc(ancestor(h.entry, "EDITION")?.title)}</small>${h.reason ? `<p>${esc(h.reason)}</p>` : ""}</div><span class="${h.scoreType.toLowerCase()}">${titleCase(h.scoreType)} ${score(h.previousScore)} → ${score(h.newScore)}</span></div>`).join("");
}
function evolution(e) {
    if (!e.history.length)
        return empty("Your first score starts the chart.");
    const events = [...e.history];
    const W = 440,
        H = 145;
    function x(i) {
        return 25 + (W - 45) * i / Math.max(1, events.length - 1)
    }
    const y = v => H - 18 - v * 10.8;
    const series = ["PERSONAL", "GENERAL"].map((kind, j) => {
        let last = null,
            path = "",
            dots = "";
        events.forEach((h, i) => {
            if (h.scoreType !== kind) {
                if (last != null)
                    path += ` H${x(i)}`;
                return
            }
            if (last != null)
                path += ` H${x(i)}`;
            if (h.newScore != null) {
                path += last == null ? ` M${x(i)} ${y(h.newScore)}` : ` V${y(h.newScore)}`;
                const label = `${fmtDate(h.changedAt)} · ${titleCase(kind)} ${score(h.newScore)}`;
                dots += `<circle tabindex="0" role="button" aria-label="${esc(label)}" data-chart="${esc(label)}" cx="${x(i)}" cy="${y(h.newScore)}" r="3.5"><title>${esc(label)}</title></circle>`;
            }
            last = h.newScore;
        });
        return `<g fill="var(--${j ? "general" : "personal"})"><path d="${path}" fill="none" stroke="var(--${j ? "general" : "personal"})" stroke-width="2"/>${dots}</g>`;
    }).join("");
    return `<svg class="line-chart" viewBox="0 0 ${W} ${H}" aria-label="Scores by successive rating changes">${[0, 5, 10].map(v => `<path d="M22 ${y(v)}h405" stroke="#38323e"/><text x="2" y="${y(v) + 4}" fill="#b3abbc" font-size="10">${v}</text>`).join("")}${series}</svg><p class="chart-detail" aria-live="polite"><span class="personal">Personal</span> · <span class="general">General</span> · ${events.length} score changes</p>`;
}
function trackRow(s) {
    return `<div class="track"><span class="pos">${s.position}</span><a class="grow" href="${linkTo(s)}"><b>${esc(s.title)}</b><small>${duration(s.durationSeconds)}</small></a>${ratingInputs(s)}${heart(s)}</div>`;
}
function editionStats(e) {
    const songs = tracks(e),
        p = progress(e);
    const avg = k => {
        const values = songs.map(s => s[k]).filter(v => v != null);
        return values.length ? score(values.reduce((a, b) => a + b, 0) / values.length) : "—"
    };
    return `<div class="dual"><div><b>Tracklist progress</b>${progressBar(p.rated, p.total)}</div><div><b>Song averages</b><p><span class="personal">Personal ${avg("personal")}</span> · <span class="general">General ${avg("general")}</span></p><small>${duration(songs.reduce((a, s) => a + (s.durationSeconds ?? 0), 0), true)} known duration</small></div></div>`;
}
function editionPage(e) {
    const album = ancestor(e, "ALBUM"),
        a = ancestor(e, "ARTIST");
    pane(`<section class="panel album-head" style="--h:${hue(e.title + e.id)}">${cover(e, false, true)}<div class="grow"><a class="text-link" href="${linkTo(a)}">${esc(a.title)}</a><h1>${esc(album.title)}</h1><p>${esc(e.title)} · ${e.releaseYear ?? "Year unknown"} · ${titleCase(e.releaseType)}</p><div class="actions">${heart(e)}${button("Edit edition", "metadata", e.id)}${button("Delete edition", "delete", e.id, "quiet danger")}</div></div></section>
     <section class="panel stack"><div class="spread"><div class="row"><label>Edition<select id="edition-switch">${options(album.children.map(v => [v.id, v.title]), e.id)}</select></label><label>Listening status<select id="status">${statusOptions(e)}</select></label></div>${button("Finish Album", "finish", e.id, "primary")}</div><div id="edition-stats">${editionStats(e)}</div>${e.firstFinished ? `<small>First finished ${fmtDate(e.firstFinished)}</small>` : ""}</section>
     <section class="panel"><div class="spread section-title"><h2>Tracklist</h2>${button("Add disc", "append", e.id)}</div>${e.children.map(d => `<div><div class="spread">${e.children.length > 1 ? `<h3>${esc(d.title)}</h3>` : "<span></span>"}<div class="actions">${button("Add song", "append", d.id, "quiet compact")}${button("Edit disc", "metadata", d.id, "quiet compact")}${button("Delete disc", "delete", d.id, "quiet compact danger")}</div></div>${d.children.map(trackRow).join("") || empty("This disc has no songs.")}</div>`).join("") || empty("Add a disc to begin a tracklist.")}</section>` + journalPanels(e));
}
function statusOptions(e) {
    return options([["WANT_TO_LISTEN", "Want to Listen"], ["LISTENING", "Listening"], ...(e.status === "COMPLETED" ? [["COMPLETED", "Completed"]] : [])], e.status);
}
function songPage(s) {
    const edition = ancestor(s, "EDITION"),
        album = ancestor(s, "ALBUM"),
        a = ancestor(s, "ARTIST"),
        disc = ancestor(s, "DISC");
    const norm = v => v.trim().toLowerCase().replace(/\s+/g, " ");
    const matches = state.all.filter(other => other.kind === "SONG" && other.id !== s.id &&
    (s.musicBrainzId && other.musicBrainzId ? s.musicBrainzId === other.musicBrainzId : norm(s.title) === norm(other.title) && s.durationSeconds === other.durationSeconds));
    pane(`<section class="panel album-head" style="--h:${hue(edition.title + edition.id)}">${cover(edition, false, true)}<div class="grow"><a class="text-link" href="${linkTo(edition)}">${esc(album.title)} · ${esc(edition.title)}</a><h1>${esc(s.title)}</h1><p>${esc(a.title)} · ${edition.children.length > 1 ? esc(disc.title) + " · " : ""}Track ${s.position} · ${duration(s.durationSeconds)}</p><div class="actions">${heart(s)}${button("Edit song", "metadata", s.id)}${button("Delete song", "delete", s.id, "quiet danger")}</div></div></section>` + journalPanels(s) + (matches.length ? `<section class="panel"><h2>Other occurrences</h2><p class="sub">Copy both scores and the review once. Each occurrence keeps its own journal.</p>${matches.map(m => `<div class="list-item"><a class="grow" href="${linkTo(m)}">${esc(ancestor(m, "ARTIST").title)} · ${esc(ancestor(m, "ALBUM").title)} · ${esc(ancestor(m, "EDITION").title)}<small>Track ${m.position} · ${score(m.personal)} / ${score(m.general)}</small></a>${button("Copy from here", "copy", m.id)}</div>`).join("")}</section>` : ""));
}
let ratingQueue = Promise.resolve();
function saveRating(input) {
    if (!input.checkValidity() || input.validity.badInput) {
        input.reportValidity();
        return
    }
    const {id, rating: k} = input.dataset,
        previous = input.dataset.original === "" ? null : Number(input.dataset.original);
    const value = input.value === "" ? null : Number(input.value);
    if (value === previous)
        return;
    const reason = $("#rating-reason")?.value || null;
    input.dataset.original = input.value;
    ratingQueue = ratingQueue.then(async () => {
        try {
            await request(`entries/${id}/rating`, "PATCH", {
                type: k.toUpperCase(),
                value,
                previous,
                reason
            });
            await reload();
            const e = current();
            if (e?.kind === "EDITION" && $("#edition-stats")) {
                $("#edition-stats").innerHTML = editionStats(e);
                $("#status").innerHTML = statusOptions(e)
            }
            if (e && $("#entry-chart")) {
                $("#entry-chart").innerHTML = evolution(e);
                $("#entry-history").innerHTML = historyRows(e.history.map(h => ({
                    ...h,
                    entry: e
                })))
            }
            if (reason && $("#rating-reason")?.value === reason)
                $("#rating-reason").value = "";
            notify("Score saved.");
        } catch (error) {
            input.value = previous ?? "";
            input.dataset.original = input.value;
            report(error)
        }
    });
}
forms["review-form"] = async form => {
    const e = current(),
        text = new FormData(form).get("review");
    await request(`entries/${e.id}/review`, "PUT", {
        text
    });
    e.review = text;
    notify("Review saved.");
};
actions.note = el => {
    const id = el.dataset.id;
    dialog("Add impression", field("date", "Date", dateNow(), `required max="${dateNow()}"`, "date") + `<label>Impression<textarea name="text" required maxlength="12000"></textarea></label>`, "Save impression", async f => {
        await request(`entries/${id}/impressions`, "POST", Object.fromEntries(f));
        await sync();
        notify("Impression saved.");
    });
};
actions.finish = el => {
    const e = state.byId.get(el.dataset.id),
        p = progress(e);
    if (!p.total || p.rated !== p.total || e.personal == null || e.general == null) {
        dialog("Finish Album", `<p>${p.rated} of ${p.total} songs have both scores. Rate every song and the edition in both categories to finish.</p>`);
        return
    }
    dialog("Finish Album", e.firstFinished ? `<p>First finished ${fmtDate(e.firstFinished)}. This date is permanent.</p>` : field("date", "First completion date", dateNow(), `required max="${dateNow()}"`, "date"), "Finish Album", async f => {
        await request(`entries/${e.id}/finish`, "POST", {
            date: f.get("date")
        });
        await sync();
        notify("Album completed.");
    });
};
actions.copy = el => {
    const target = current().id;
    dialog("Copy scores and review?", `<p>This replaces both scores and the main review for this occurrence. Its impressions and existing history are kept.</p>`, "Copy", async () => {
        await request(`entries/${target}/copy`, "POST", {
            sourceId: el.dataset.id
        });
        await sync();
        notify("Scores and review copied.");
    });
};
changes.status = async el => {
    const e = current();
    try {
        await request(`entries/${e.id}/status`, "PUT", {
            value: el.value
        });
        e.status = el.value;
        el.innerHTML = statusOptions(e);
        notify("Status updated.")
    } catch (error) {
        el.value = e.status;
        throw error
    }
};
changes["edition-switch"] = el => go("#edition/" + el.value);
function historyPage() {
    const entries = state.all.filter(e => e.kind === "EDITION" || e.kind === "SONG");
    const rows = entries.flatMap(entry => entry.history.map(h => ({
        ...h,
        entry
    })));
    const finished = entries.filter(e => e.firstFinished).sort((a, b) => b.firstFinished.localeCompare(a.firstFinished));
    pane(heading("Rating History", "Your score changes and first album completions.") +
    `<div class="dual"><section class="panel"><h2>Score changes</h2>${historyRows(rows)}</section><section class="panel"><h2>First completions</h2>${finished.map(e => `<div class="list-item">${cover(e, true)}<a class="grow" href="${linkTo(e)}"><b>${esc(labelOf(e))}</b><small>${esc(e.title)} · ${fmtDate(e.firstFinished)}</small></a></div>`).join("") || empty("Finish an album to record its first completion.")}</section></div>`);
}
