let dashboardData,
    statsVersion = 0;
const chartSettings = {
    distribution: "songPersonal",
    rank: "editionGeneral"
};
const seriesOptions = [["songPersonal", "Songs · Personal"], ["songGeneral", "Songs · General"], ["editionPersonal", "Editions · Personal"], ["editionGeneral", "Editions · General"]];
function chartSelect(name) {
    return `<select id="${name}" aria-label="${name === "rank" ? "Rankings" : "Distribution"} series" class="mini-select">${options(seriesOptions, chartSettings[name])}</select>`
}
function distribution(s) {
    const key = chartSettings.distribution,
        bins = s.distribution[key],
        max = Math.max(1, ...bins);
    return `<div class="bars ${key.endsWith("General") ? "general-chart" : ""}">${bins.map((n, i) => {const label = `Score ${i === 10 ? "10" : i + "–" + i + ".9"} · ${n} ${key.startsWith("song") ? "songs" : "editions"}`;return `<button type="button" class="bar" data-chart="${esc(label)}" aria-label="${esc(label)}" title="${esc(label)}"><i style="height:${Math.round(85 * n / max)}%"></i>${i}</button>`}).join("")}</div><p class="chart-detail" aria-live="polite">Select a score band for its count.</p>`;
}
function rankings(s) {
    const entries = s.rankings[chartSettings.rank];
    return entries.length ? entries.map((r, i) => `<a class="list-item" href="#${chartSettings.rank.startsWith("song") ? "song" : "edition"}/${r.id}"><span class="pos">${i + 1}</span><div class="grow"><b>${esc(r.title)}</b><small>${esc(r.context)}</small></div><b class="${chartSettings.rank.endsWith("General") ? "general" : "personal"}">${score(r.score)}</b></a>`).join("") : empty("Rate a song or an edition to start this ranking.");
}
function growth(s) {
    const months = Object.entries(s.additions).sort(([a], [b]) => a.localeCompare(b));
    if (!months.length)
        return empty("New editions will appear by month.");
    let total = 0;
    const points = months.map(([month, n], i) => {
        total += n;
        return {
            month,
            n,
            total,
            x: 25 + 380 * i / Math.max(1, months.length - 1),
            y: 115 - 90 * total / s.editions
        }
    });
    return `<svg class="line-chart" viewBox="0 0 430 140" aria-label="Cumulative editions by month"><path d="M25 117h380" stroke="#48404e"/><polyline fill="none" stroke="var(--personal)" stroke-width="2.5" points="${points.map(p => `${p.x},${p.y}`).join(" ")}"/>${points.map(p => {const label = `${p.month} · ${p.n} added · ${p.total} total`;return `<circle role="button" tabindex="0" data-chart="${label}" aria-label="${label}" cx="${p.x}" cy="${p.y}" r="5" fill="var(--personal)"><title>${label}</title></circle>`}).join("")}</svg><p class="chart-detail">${months[0][0]} to ${months.at(-1)[0]} · Select a month to inspect.</p>`;
}
function statsContent(s) {
    return `<div class="metrics">${metric("Artists", s.artists, s.albums + " distinct albums", "artists")}${metric("Album editions", s.editions, s.finishedAlbums + " albums completed", "disc")}${metric("Songs", s.songs, s.ratedSongs + " fully rated", "song")}${metric("Listening time", duration(s.durationSeconds, true), s.unknownDurations ? s.unknownDurations + " unknown lengths" : "Known track lengths", "clock")}</div>
     <div class="dual"><section class="panel"><div class="spread"><h2>Score distribution</h2>${chartSelect("distribution")}</div><div id="distribution-chart">${distribution(s)}</div></section>
     <section class="panel"><h2>Collection progress</h2>${progressBar(s.ratedSongs, s.songs)}<div class="list-item"><span class="grow">Album editions completed</span><b>${s.finishedEditions} / ${s.editions}</b></div><div class="list-item"><span class="grow">Song averages</span><b class="personal">${score(s.songPersonal)}</b><b class="general">${score(s.songGeneral)}</b></div><div class="list-item"><span class="grow">Edition averages</span><b class="personal">${score(s.editionPersonal)}</b><b class="general">${score(s.editionGeneral)}</b></div><small><span class="personal">Personal</span> / <span class="general">General</span></small></section></div>
     <div class="dual"><section class="panel"><div class="spread"><h2>Top rated</h2>${chartSelect("rank")}</div><div id="rankings">${rankings(s)}</div></section><section class="panel"><h2>Collection growth</h2><p class="sub">Cumulative editions by month added</p>${growth(s)}</section></div>`;
}
async function loadStats() {
    const v = ++statsVersion,
        f = filters.dashboard,
        params = new URLSearchParams();
    if (f.artist)
        params.set("artist", f.artist);
    if (f.period)
        params.set(f.period[0] === "d" ? "decade" : "year", f.period.slice(1));
    if (f.favorite)
        params.set("favorite", "true");
    if (f.reviewed)
        params.set("reviewed", "true");
    const s = await request("summary?" + params);
    if (state.page !== "dashboard" || v !== statsVersion)
        return;
    dashboardData = s;
    $("#stats-body").innerHTML = statsContent(s);
}
async function dashboardPage() {
    const editions = state.all.filter(e => e.kind === "EDITION").sort((a, b) => b.createdAt.localeCompare(a.createdAt));
    const latest = editions[0];
    const hero = `<section class="hero"><div class="hero-copy"><h1>Dashboard</h1><p class="sub">${latest ? "Your collection, scores and listening progress." : "Your collection starts with the first record."}</p><a class="button" href="${latest ? linkTo(latest) : "#import"}">${latest ? "Open latest edition" : "Add your first album"} ${icon("arrow")}</a></div><div class="vinyl" aria-hidden="true"></div></section>`;
    pane(hero + `<section class="stack"><div><h2>Collection overview</h2><p class="sub compact">Filters select editions and their tracklists.</p></div>${filterBar("dashboard")}</section><div id="stats-body" class="stack"><p class="muted">Loading statistics…</p></div>` +
    (editions.length ? `<section><div class="spread section-title"><h2>Recently added</h2><a class="text-link" href="#collection">View collection →</a></div><div class="cards">${editions.slice(0, 5).map(albumCard).join("")}</div></section>` : ""));
    await loadStats();
}
changes.distribution = el => {
    chartSettings.distribution = el.value;
    $("#distribution-chart").innerHTML = distribution(dashboardData)
};
changes.rank = el => {
    chartSettings.rank = el.value;
    $("#rankings").innerHTML = rankings(dashboardData)
};
function inspectChart(el) {
    const box = el.closest(".panel")?.querySelector(".chart-detail");
    if (box)
        box.textContent = el.dataset.chart
}
