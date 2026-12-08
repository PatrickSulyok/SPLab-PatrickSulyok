const releaseTypes = ["STUDIO_ALBUM", "LIVE_ALBUM", "EP", "SINGLE", "COMPILATION"];
const baseFilter = () => ({
    q: "",
    artist: "",
    period: "",
    favorite: false,
    reviewed: false,
    sort: "title"
});
const filters = {
    collection: baseFilter(),
    favorites: {
        ...baseFilter(),
        favorite: true
    },
    artists: baseFilter(),
    dashboard: baseFilter()
};
function filterBar(key) {
    const f = filters[key],
        analytics = key === "dashboard",
        artistsOnly = key === "artists";
    const years = [...new Set(state.all.filter(e => e.releaseYear).map(e => e.releaseYear))].sort((a, b) => b - a);
    const periods = [...new Set(years.map(y => Math.floor(y / 10) * 10))].map(d => ["d" + d, d + "s"]).concat(years.map(y => ["y" + y, y]));
    return `<div class="filters" data-filters="${key}">
     ${analytics ? "" : `<label class="query">Search<input type="search" data-filter="q" value="${esc(f.q)}" placeholder="${artistsOnly ? "Artist name" : "Artist, album or song"}"></label>`}
     ${artistsOnly ? "" : `<label>Artist<select data-filter="artist">${options([["", "All artists"], ...state.roots.map(a => [a.id, a.title])], f.artist)}</select></label>
     <label>Year or decade<select data-filter="period">${options([["", "All years"], ...periods], f.period)}</select></label>`}
     ${analytics || artistsOnly ? "" : `<label>Sort by<select data-filter="sort">${options([["title", "Title A–Z"], ["newest", "Newest release"], ["oldest", "Oldest release"], ["personal", "Personal score"], ["general", "General score"]], f.sort)}</select></label>`}
     ${analytics || key === "collection" ? `<label class="check"><input type="checkbox" data-filter="favorite" ${f.favorite ? "checked" : ""}> Favorites</label>` : ""}
     ${artistsOnly ? "" : `<label class="check"><input type="checkbox" data-filter="reviewed" ${f.reviewed ? "checked" : ""}> Has review</label>`}</div>`;
}
function matches(e, f) {
    const a = ancestor(e, "ARTIST"),
        album = ancestor(e, "ALBUM"),
        edition = ancestor(e, "EDITION");
    if (f.artist && a?.id !== f.artist)
        return false;
    const year = edition?.releaseYear;
    if (f.period && (f.period[0] === "d" ? Math.floor(year / 10) * 10 : Number(year)) !== Number(f.period.slice(1)))
        return false;
    if (f.favorite && !(e.favorite || (e.kind === "EDITION" && album?.favorite)))
        return false;
    if (f.reviewed && !e.review)
        return false;
    const q = f.q.toLocaleLowerCase().trim();
    return !q || [e.title, album?.title, a?.title, edition?.title].some(v => v?.toLocaleLowerCase().includes(q));
}
function labelOf(e) {
    return e.kind === "EDITION" ? ancestor(e, "ALBUM").title : e.title
}
function sorted(list, sort) {
    const year = e => ancestor(e, "EDITION")?.releaseYear;
    return [...list].sort((a, b) => {
        if (sort === "personal" || sort === "general") {
            const d = (b[sort] ?? -1) - (a[sort] ?? -1);
            if (d)
                return d
        }
        if (sort === "newest" || sort === "oldest") {
            const x = year(a),
                y = year(b);
            if (x !== y)
                return x == null ? 1 : y == null ? -1 : sort === "newest" ? y - x : x - y
        }
        return labelOf(a).localeCompare(labelOf(b)) || a.title.localeCompare(b.title);
    });
}
function albumCard(e) {
    const a = ancestor(e, "ARTIST"),
        album = ancestor(e, "ALBUM");
    return `<a class="item-card" href="${linkTo(e)}">${cover(e)}<h3>${esc(album.title)}</h3><p>${esc(a.title)} · ${e.releaseYear ?? "Year unknown"}</p><p>${esc(e.title)}</p><div class="row compact"><span class="personal">P ${score(e.personal)}</span><span class="general">G ${score(e.general)}</span></div></a>`
}
function songLine(s) {
    const e = ancestor(s, "EDITION");
    return `<div class="list-item">${cover(e, true)}<a class="grow" href="${linkTo(s)}"><b>${esc(s.title)}</b><small>${esc(ancestor(s, "ARTIST").title)} · ${esc(ancestor(s, "ALBUM").title)} · ${esc(e.title)}</small></a><span class="personal">${score(s.personal)}</span><span class="general">${score(s.general)}</span>${heart(s)}</div>`
}
function collectionResults(key) {
    const f = filters[key],
        editions = sorted(state.all.filter(e => e.kind === "EDITION" && matches(e, f)), f.sort);
    const songs = sorted(state.all.filter(e => e.kind === "SONG" && matches(e, f)), f.sort);
    const artists = f.q && !f.period && !f.reviewed && !f.favorite ? state.roots.filter(e => (!f.artist || e.id === f.artist) && e.title.toLowerCase().includes(f.q.toLowerCase().trim())) : [];
    return `${artists.length ? `<section><h2 class="section-title">Artists</h2><div class="artist-grid">${artists.map(artistCard).join("")}</div></section>` : ""}
     <section><h2 class="section-title">Album editions <small>(${editions.length})</small></h2>${editions.length ? `<div class="cards">${editions.map(albumCard).join("")}</div>` : empty(key === "favorites" ? "Your favorite albums will appear here." : "No editions match this view.", key === "collection" ? "import" : "", "Add an album")}</section>
     <section class="panel"><h2>Songs <small>(${songs.length})</small></h2>${songs.length ? `<div class="list">${songs.map(songLine).join("")}</div>` : empty("No matching songs.")}</section>`;
}
function collectionPage(key) {
    pane(heading(names[key], key === "favorites" ? "The albums and songs you keep coming back to." : "Browse your albums, editions and tracklists.") + filterBar(key) + `<div class="stack" id="results">${collectionResults(key)}</div>`);
}
function artistCard(a) {
    return `<a class="artist-card" href="${linkTo(a)}"><span class="initial">${esc(a.title.slice(0, 1).toUpperCase())}</span><div><h3>${esc(a.title)}</h3><small>${a.children.length} albums</small></div></a>`
}
function artistResults() {
    const q = filters.artists.q.trim().toLowerCase();
    const found = state.roots.filter(a => a.title.toLowerCase().includes(q)).sort((a, b) => a.title.localeCompare(b.title));
    return found.length ? `<div class="artist-grid">${found.map(artistCard).join("")}</div>` : empty("No artists found.", "import", "Add an album")
}
function artistsPage() {
    pane(heading("Artists", `${state.roots.length} artists in your collection`) + filterBar("artists") + `<div id="results">${artistResults()}</div>`)
}
async function artistPage(a, token) {
    const s = await request("summary?artist=" + a.id);
    if (token !== state.version)
        return;
    pane(heading(a.title, "Artist collection", button("Edit artist", "metadata", a.id) + button("Delete artist", "delete", a.id, "quiet danger")) +
    `<div class="metrics">${metric("Albums", s.albums, s.finishedAlbums + " completed", "disc")}${metric("Rated songs", s.ratedSongs, s.songs + " songs", "song")}${metric("Duration", duration(s.durationSeconds, true), "Known track lengths", "clock")}${metric("Song averages", `${score(s.songPersonal)} / ${score(s.songGeneral)}`, "Personal / General", "history")}</div>
     <div class="panel"><h2>Edition averages</h2><p><span class="personal">Personal ${score(s.editionPersonal)}</span> · <span class="general">General ${score(s.editionGeneral)}</span></p></div>
     ${a.children.map(album => `<section><div class="spread section-title"><h2>${esc(album.title)}</h2><div class="actions">${heart(album)}${button("Edit album", "metadata", album.id, "quiet")}${button("Delete album", "delete", album.id, "quiet danger")}</div></div>${album.children.length ? `<div class="cards">${album.children.map(albumCard).join("")}</div>` : empty("This album has no editions.", "import", "Add an edition")}</section>`).join("") || empty("This artist has no albums.", "import", "Add an album")}`);
}
actions.metadata = el => {
    const e = state.byId.get(el.dataset.id);
    let html = field("title", "Title", e.title, 'required maxlength="500"');
    if (e.kind === "EDITION")
        html += field("year", "Release year", e.releaseYear, 'min="1" max="9999"', "number") + `<label>Release type<select name="releaseType">${options(releaseTypes.map(v => [v, titleCase(v)]), e.releaseType)}</select></label>` + field("cover", "Cover URL", e.coverUrl, 'maxlength="2000" placeholder="https://…"', "url");
    if (e.kind === "SONG")
        html += field("seconds", "Duration in seconds", e.durationSeconds, 'min="0" max="604800"', "number");
    dialog("Edit " + e.kind.toLowerCase(), html, "Save changes", async f => {
        await request("entries/" + e.id, "PUT", {
            title: f.get("title"),
            releaseType: f.get("releaseType"),
            year: f.get("year") ? Number(f.get("year")) : null,
            coverUrl: f.get("cover"),
            durationSeconds: f.get("seconds") ? Number(f.get("seconds")) : null
        });
        await sync();
        notify("Changes saved.");
    });
};
actions.delete = el => {
    const e = state.byId.get(el.dataset.id);
    let count = 0;
    function visit(n) {
        count++;
        n.children.forEach(visit)
    }
    visit(e);
    const parent = state.parent.get(e.id),
        destination = parent ? linkTo(parent) : "#artists";
    dialog("Delete " + e.kind.toLowerCase() + "?", `<p><b>${esc(e.title)}</b> will be permanently deleted${count > 1 ? ` along with ${count - 1} nested items` : ""}. Associated scores, reviews, impressions and rating history will also be removed.</p>`, "Delete permanently", async () => {
        await request(`entries/${e.id}?confirmed=true`, "DELETE");
        await reload();
        if (!current() && state.id)
            go(destination === location.hash ? "#collection" : destination);
        else
            await render();
        notify("Deleted.");
    });
};
actions.append = el => {
    const p = state.byId.get(el.dataset.id),
        song = p.kind === "DISC";
    dialog(song ? "Add song" : "Add disc", field("title", "Title", song ? "" : "Disc " + (p.children.length + 1), 'required maxlength="500"') + (song ? field("seconds", "Duration in seconds", "", "min=0 max=604800", "number") : ""), "Add", async f => {
        await request(`entries/${p.id}/children`, "POST", {
            title: f.get("title"),
            durationSeconds: f.get("seconds") ? Number(f.get("seconds")) : null
        });
        await sync();
        notify("Added.");
    });
};
actions.favorite = async el => {
    const e = state.byId.get(el.dataset.id);
    await request(`entries/${e.id}/favorite`, "PUT", {
        value: !e.favorite
    });
    e.favorite = !e.favorite;
    if (state.page === "favorites")
        $("#results").innerHTML = collectionResults("favorites");
    else
        $$(`button[data-action="favorite"][data-id="${e.id}"]`).forEach(b => b.outerHTML = heart(e));
    notify(e.favorite ? "Added to favorites." : "Removed from favorites.");
};
