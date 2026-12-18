let suites = [];
let activeSuiteId = "sort-idempotence";
let lastResult = null;

const $ = (id) => document.getElementById(id);

async function init() {
  const res = await fetch("/api/suites");
  suites = await res.json();
  renderSuiteList();
  bindEvents();
  if (suites.length > 0) {
    activeSuiteId = suites[0].id;
    $("seedInput").value = suites[0].defaultSeed;
    await runCurrent();
  }
}

function renderSuiteList() {
  const el = $("suiteList");
  el.innerHTML = "";
  suites.forEach((s) => {
    const btn = document.createElement("button");
    btn.className = "suite-item" + (s.id === activeSuiteId ? " active" : "");
    btn.innerHTML = `<div class="name">${escapeHtml(s.name)}</div><div class="cat">${escapeHtml(s.category)}</div>`;
    btn.onclick = async () => {
      activeSuiteId = s.id;
      $("seedInput").value = s.defaultSeed;
      renderSuiteList();
      await runCurrent();
    };
    el.appendChild(btn);
  });
}

function bindEvents() {
  $("runBtn").onclick = () => runCurrent();
  $("randomSeedBtn").onclick = () => {
    const hi = Math.floor(Math.random() * 0xffffffff).toString(16).padStart(8, "0");
    const lo = Math.floor(Math.random() * 0xffffffff).toString(16).padStart(8, "0");
    $("seedInput").value = `0x${hi}${lo}`;
    runCurrent();
  };
  document.querySelectorAll(".tab").forEach((tab) => {
    tab.onclick = () => {
      document.querySelectorAll(".tab").forEach((t) => t.classList.remove("active"));
      document.querySelectorAll(".panel").forEach((p) => p.classList.remove("active"));
      tab.classList.add("active");
      $("tab-" + tab.dataset.tab).classList.add("active");
    };
  });
}

async function runCurrent() {
  const seed = encodeURIComponent($("seedInput").value.trim());
  const tests = encodeURIComponent($("testsInput").value || "200");
  const res = await fetch(`/api/run?suite=${encodeURIComponent(activeSuiteId)}&seed=${seed}&tests=${tests}`);
  const data = await res.json();
  if (data.error) return;
  lastResult = data;
  renderResult(data);
}

function renderResult(r) {
  $("suiteCategory").textContent = r.category;
  $("suiteName").textContent = r.name;
  $("suiteDesc").textContent = r.description;
  $("durationText").textContent = `${r.durationMs.toFixed(2)} ms · seed ${r.seed}`;

  const badge = $("statusBadge");
  if (r.passed) {
    badge.textContent = "PASSING";
    badge.className = "badge passing";
    $("initialCe").textContent = "No counterexample found";
    $("minimalCe").textContent = "All invariants held";
  } else {
    badge.textContent = "FAILING";
    badge.className = "badge failing";
    $("initialCe").textContent = r.initialCounterexample ?? "—";
    $("minimalCe").textContent = r.minimalCounterexample ?? "—";
  }

  $("kpiTests").textContent = r.testsRun;
  $("kpiShrinks").textContent = r.shrinkSteps;
  $("kpiCandidates").textContent = r.candidatesExplored;
  $("kpiReduction").textContent = r.passed ? "—" : `${r.reductionPercent.toFixed(1)}%`;
  $("kpiEntropy").textContent = `${r.distribution.entropyBits.toFixed(2)} bits`;

  renderTrace(r.trace);
  renderDistribution(r.distribution);
}

function renderTrace(trace) {
  const el = $("treeList");
  el.innerHTML = "";
  if (!trace || trace.length === 0) {
    el.innerHTML = `<div class="muted" style="padding:12px;">No shrink trace generated because this property passed all tests.</div>`;
    $("inspectorBody").textContent = "Switch to the Distribution & Coverage tab to inspect generator coverage for this passing run.";
    return;
  }

  trace.forEach((node, idx) => {
    const row = document.createElement("div");
    const indent = Math.min(node.depth * 14, 98);
    row.className = `node-row status-${node.status}` + (node.winningPath ? " winning" : "");
    row.style.marginLeft = `${indent}px`;

    const dotClass =
      node.status === "root_failure" ? "root" :
      node.status === "minimal" ? "minimal" :
      node.status === "shrunk_failure" ? "shrunk" : "passed";

    row.innerHTML = `
      <i class="dot ${dotClass}"></i>
      <span class="node-val">${escapeHtml(node.value)}</span>
      <span class="node-rule">${escapeHtml(node.rule)}</span>
    `;
    row.onclick = () => selectNode(row, node);
    el.appendChild(row);
    if (idx === trace.length - 1 || node.status === "minimal") {
      if (node.status === "minimal") selectNode(row, node);
    }
  });
}

function selectNode(row, node) {
  document.querySelectorAll(".node-row").forEach((r) => r.classList.remove("selected"));
  row.classList.add("selected");
  $("inspectorBody").innerHTML = `
    <div class="kv"><label>Node ID / Depth</label><span>#${node.id} · depth ${node.depth}</span></div>
    <div class="kv"><label>Status</label><span>${escapeHtml(node.status.replace("_", " ").toUpperCase())}</span></div>
    <div class="kv"><label>Shrink Rule</label><code>${escapeHtml(node.rule)}</code></div>
    <div class="kv"><label>Size Metric</label><span>${node.sizeMetric}</span></div>
    <div class="kv"><label>On Winning Path</label><span>${node.winningPath ? "Yes" : "No (pruned branch)"}</span></div>
    <div class="kv"><label>Counterexample Value</label><code>${escapeHtml(node.value)}</code></div>
  `;
}

function renderDistribution(dist) {
  const hist = $("histogramChart");
  hist.innerHTML = dist.buckets.map((b) => `
    <div class="bar-row">
      <span>${escapeHtml(b.label)}</span>
      <div class="bar-track"><div class="bar-fill" style="width:${Math.max(2, b.percent)}%"></div></div>
      <span class="bar-stat">${b.count} (${b.percent}%)</span>
    </div>
  `).join("");

  const edges = $("edgeCaseList");
  edges.innerHTML = dist.edgeCases.map((e) => `
    <div class="bar-row">
      <span style="white-space:nowrap;overflow:hidden;text-overflow:ellipsis;" title="${escapeHtml(e.label)}">${escapeHtml(e.label)}</span>
      <div class="bar-track"><div class="bar-fill edge" style="width:${Math.max(2, e.hitRatePercent)}%"></div></div>
      <span class="bar-stat">${e.hitRatePercent}%</span>
    </div>
  `).join("");
}

function escapeHtml(s) {
  return String(s).replace(/&/g, "&amp;").replace(/</g, "&lt;").replace(/>/g, "&gt;").replace(/"/g, "&quot;");
}

init();
