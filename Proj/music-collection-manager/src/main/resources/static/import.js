const newTrack = () => ({
    title: "",
    durationSeconds: null,
    recordingId: null
});
const newDisc = () => ({
    title: "",
    tracks: [newTrack()]
});
const blankDraft = () => ({
    artist: "",
    album: "",
    edition: "Standard edition",
    year: null,
    releaseType: "STUDIO_ALBUM",
    coverUrl: "",
    groupId: null,
    releaseId: null,
    discs: [newDisc()]
});
const importer = {
    mode: "search",
    artist: "",
    album: "",
    group: null,
    groups: null,
    releases: null,
    draft: null,
    busy: false,
    error: "",
    task: 0,
    back: []
};
function draftTrack(t, d, i) {
    return `<div class="edit-track"><span class="pos">${i + 1}</span><label>Song title<input required maxlength="500" data-track-key="title" data-d="${d}" data-i="${i}" value="${esc(t.title)}"></label><label>Seconds<input type="number" min="0" max="604800" step="1" data-track-key="durationSeconds" data-d="${d}" data-i="${i}" value="${t.durationSeconds ?? ""}"></label><button type="button" class="quiet" aria-label="Remove track ${i + 1}" data-action="removeTrack" data-d="${d}" data-i="${i}">×</button></div>`
}
function draftForm() {
    const v = importer.draft;
    return `<form class="stack" id="draft-form"><section class="panel stack"><div class="spread"><h2>${v.releaseId ? "Review import" : "Album details"}</h2>${v.coverUrl ? cover(v, true) : ""}</div><div class="form-grid">
     ${field("artist", "Artist", v.artist, "required maxlength=500")}${field("album", "Album title", v.album, "required maxlength=500")}
     ${field("edition", "Edition", v.edition, "required maxlength=500")}${field("year", "Release year", v.year, "min=1 max=9999", "number")}
     <label>Release type<select name="releaseType">${options(releaseTypes.map(x => [x, titleCase(x)]), v.releaseType)}</select></label>${field("coverUrl", "Cover image URL", v.coverUrl, 'maxlength=2000 placeholder="https://…"', "url")}</div></section>
     <section class="panel stack"><div class="spread"><h2>Discs and songs</h2>${button("Add disc", "addDraftDisc")}</div>${v.discs.map((d, i) => `<div class="disc-editor"><div class="spread"><label>Disc ${i + 1} name<input data-disc="${i}" maxlength="500" placeholder="Disc ${i + 1}" value="${esc(d.title)}"></label>${button("Remove disc", "removeDraftDisc", i, "quiet danger")}</div>${d.tracks.map((t, j) => draftTrack(t, i, j)).join("")}${button("＋ Add song", "addDraftTrack", i)}</div>`).join("")}</section>
     <div class="actions"><button type="submit" class="primary">Save edition to collection</button>${button("Discard draft", "discardDraft", "", "quiet")}</div></form>`;
}
function importChoices(page, kind) {
    if (!page)
        return "";
    const isGroup = kind === "group",
        key = isGroup ? "groups" : "releases",
        previous = importer.back.filter(p => p.key === key).at(-1)?.offset;
    return `<section class="panel stack"><h2>${isGroup ? "Select an album" : "Select an edition"}</h2>${page.choices.length ? `<div class="results stack">${page.choices.map(c => `<button type="button" data-action="${isGroup ? "selectGroup" : "selectRelease"}" data-id="${c.id}"><span><b>${esc(c.title)}</b><small class="sub" style="display:block">${esc(c.details)}</small></span></button>`).join("")}</div>` : empty("No matches. Try another spelling or add the album manually.")}
     <div class="actions">${previous != null ? button("Previous", "previousResults", key) : ""}<small>${page.choices.length ? `${page.offset + 1}–${page.offset + page.choices.length} of ${page.total}` : "0 results"}</small>${page.choices.length && page.offset + page.choices.length < page.total ? button("Next", "nextResults", key) : ""}</div></section>`;
}
function importPage() {
    const m = importer;
    let body = m.mode === "draft" ? draftForm() : `<section class="panel stack"><h2>Find an album</h2><form id="search-form" class="filters">
     ${field("artist", "Artist", m.artist, 'required maxlength=300 placeholder="Artist name"')}${field("album", "Album", m.album, 'required maxlength=300 placeholder="Album title"')}
     <button class="primary">Search MusicBrainz</button></form></section>${m.releases ? `<div class="actions">${button("← Album results", "backGroups")}</div>` + importChoices(m.releases, "release") : importChoices(m.groups, "group")}`;
    pane(heading("Import Album", "Choose a release from MusicBrainz or build a tracklist by hand.") + `<div class="tabs">${button("MusicBrainz", "searchMode", "", "tab-search")}${button(m.draft ? "Edit draft" : "Manual entry", "manualMode", "", "tab-manual")}</div><div id="import-error" class="notice" role="alert">${esc(m.error)}</div>${m.busy ? `<p class="muted" role="status">Contacting MusicBrainz…</p>` : ""}` + body);
    $(".tab-search").setAttribute("aria-pressed", m.mode === "search");
    $(".tab-manual").setAttribute("aria-pressed", m.mode === "draft");
}
function editDraft(el) {
    const v = importer.draft;
    if (!v || !el.closest("#draft-form"))
        return;
    if (el.dataset.trackKey) {
        v.discs[+el.dataset.d].tracks[+el.dataset.i][el.dataset.trackKey] = el.dataset.trackKey === "durationSeconds" ? (el.value === "" ? null : Number(el.value)) : el.value
    }
    else if (el.dataset.disc !== undefined)
        v.discs[+el.dataset.disc].title = el.value;
    else if (el.name)
        v[el.name] = el.name === "year" ? (el.value === "" ? null : Number(el.value)) : el.value;
}
async function importRequest(path, success) {
    const i = ++importer.task;
    importer.busy = true;
    importer.error = "";
    importPage();
    try {
        const data = await request(path);
        if (i === importer.task)
            success(data)
    }
    catch (error) {
        if (i === importer.task)
            importer.error = error.message
    }
    finally {
        if (i === importer.task) {
            importer.busy = false;
            if (state.page === "import")
                importPage()
        }
    }
}
function importMode(mode) {
    importer.task++;
    importer.busy = false;
    importer.error = "";
    importer.mode = mode;
    importPage()
}
actions.manualMode = () => {
    importer.draft ??= blankDraft();
    importMode("draft")
};
actions.searchMode = () => importMode("search");
actions.discardDraft = () => dialog("Discard this draft?", "<p>Your unsaved album and tracklist will be removed.</p>", "Discard", async () => {
    importer.draft = null;
    importMode("search")
});
actions.addDraftDisc = () => {
    importer.draft.discs.push(newDisc());
    importPage()
};
actions.removeDraftDisc = el => {
    importer.draft.discs.splice(+el.dataset.id, 1);
    importPage()
};
actions.addDraftTrack = el => {
    importer.draft.discs[+el.dataset.id].tracks.push(newTrack());
    importPage()
};
actions.removeTrack = el => {
    importer.draft.discs[+el.dataset.d].tracks.splice(+el.dataset.i, 1);
    importPage()
};
function fetchPage(key, offset) {
    const path = key === "groups" ? "import/groups?" + new URLSearchParams({
        artist: importer.artist,
        album: importer.album,
        offset
    }) : `import/groups/${importer.group}/releases?offset=${offset}`;
    return importRequest(path, data => {
        importer[key] = data;
        if (key === "groups")
            importer.releases = null
    });
}
forms["search-form"] = async form => {
    const data = new FormData(form);
    importer.artist = data.get("artist");
    importer.album = data.get("album");
    importer.back = [];
    importer.releases = null;
    importer.groups = null;
    await fetchPage("groups", 0);
};
actions.selectGroup = async el => {
    importer.group = el.dataset.id;
    importer.back = importer.back.filter(p => p.key !== "releases");
    await fetchPage("releases", 0)
};
actions.backGroups = () => {
    importer.releases = null;
    importPage()
};
actions.nextResults = async el => {
    const key = el.dataset.id,
        page = importer[key];
    importer.back.push({
        key,
        offset: page.offset
    });
    await fetchPage(key, page.offset + page.choices.length)
};
actions.previousResults = async el => {
    const key = el.dataset.id,
        i = importer.back.findLastIndex(p => p.key === key);
    if (i >= 0) {
        const [prev] = importer.back.splice(i, 1);
        await fetchPage(key, prev.offset)
    }
};
actions.selectRelease = async el => {
    const load = () => importRequest("import/releases/" + el.dataset.id, data => {
        if (!data.discs.length)
            data.discs = [newDisc()];
        importer.draft = data;
        importer.mode = "draft"
    });
    if (importer.draft) {
        dialog("Replace the current draft?", "<p>The selected MusicBrainz edition will replace your unsaved draft.</p>", "Replace draft", load)
    } else
        await load();
};
forms["draft-form"] = async () => {
    const v = importer.draft;
    if (!v.discs.length || v.discs.some(d => !d.tracks.length))
        throw Error("Add at least one disc and one song per disc.");
    const id = await request("editions", "POST", v);
    importer.draft = null;
    importer.mode = "search";
    await reload();
    go("#edition/" + id);
    notify("Edition added to your collection.");
};
