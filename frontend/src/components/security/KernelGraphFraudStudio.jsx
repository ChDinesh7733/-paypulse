import React, { useState, useEffect } from 'react';
import { 
  Shield, ShieldAlert, ShieldCheck, Zap, Activity, RefreshCw, 
  AlertTriangle, Lock, Unlock, Server, Network, Terminal, CheckCircle2, 
  XCircle, ArrowRight, Play, Flame, Cpu, Eye, Scale
} from 'lucide-react';

export default function KernelGraphFraudStudio() {
  // Telemetry state
  const [xdpTelemetry, setXdpTelemetry] = useState(null);
  const [graphTelemetry, setGraphTelemetry] = useState(null);
  const [loading, setLoading] = useState(false);
  const [activeTab, setActiveTab] = useState('ebpf'); // 'ebpf' or 'graph'

  // eBPF Test Packet Form
  const [srcIp, setSrcIp] = useState('203.0.113.15');
  const [dstPort, setDstPort] = useState(443);
  const [protocol, setProtocol] = useState('TCP');
  const [tcpFlags, setTcpFlags] = useState('ACK');
  const [payloadSize, setPayloadSize] = useState(512);
  const [xdpVerdict, setXdpVerdict] = useState(null);
  const [evaluatingXdp, setEvaluatingXdp] = useState(false);

  // eBPF Blacklist Form
  const [newBlockIp, setNewBlockIp] = useState('');
  const [newBlockReason, setNewBlockReason] = useState('MALICIOUS_SCANNER');
  const [showCSource, setShowCSource] = useState(false);

  // Graph Streaming Form
  const [sourceAcc, setSourceAcc] = useState('acc_mule_alpha');
  const [targetAcc, setTargetAcc] = useState('acc_mule_bravo');
  const [txAmount, setTxAmount] = useState(49500.0);
  const [graphVerdict, setGraphVerdict] = useState(null);
  const [evaluatingGraph, setEvaluatingGraph] = useState(false);

  // Quarantined accounts & detected rings
  const [quarantinedAccounts, setQuarantinedAccounts] = useState([]);
  const [detectedRings, setDetectedRings] = useState([]);

  const fetchAllData = async () => {
    try {
      const [xdpRes, graphRes, ringsRes, quarRes] = await Promise.all([
        fetch('/api/v1/kernel/telemetry'),
        fetch('/api/v1/graph/telemetry'),
        fetch('/api/v1/graph/rings'),
        fetch('/api/v1/graph/quarantined')
      ]);

      if (xdpRes.ok) setXdpTelemetry(await xdpRes.json());
      if (graphRes.ok) setGraphTelemetry(await graphRes.json());
      if (ringsRes.ok) {
        const ringsData = await ringsRes.json();
        setDetectedRings(ringsData.rings || []);
      }
      if (quarRes.ok) {
        const quarData = await quarRes.json();
        setQuarantinedAccounts(quarData.quarantined_accounts || []);
      }
    } catch (e) {
      console.error('Failed to load telemetry:', e);
    }
  };

  useEffect(() => {
    fetchAllData();
    const interval = setInterval(fetchAllData, 5000);
    return () => clearInterval(interval);
  }, []);

  // eBPF Packet Inspection
  const handleInspectPacket = async () => {
    setEvaluatingXdp(true);
    setXdpVerdict(null);
    try {
      const res = await fetch('/api/v1/kernel/inspect-packet', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          src_ip: srcIp,
          dst_port: parseInt(dstPort),
          protocol: protocol,
          flags: tcpFlags || null,
          payload_size_bytes: parseInt(payloadSize)
        })
      });
      const data = await res.json();
      if (!res.ok) {
        setXdpVerdict(data.detail?.xdp_metadata || { verdict: 'XDP_DROP', reason: data.detail?.message || 'Dropped' });
      } else {
        setXdpVerdict(data);
      }
      fetchAllData();
    } catch (err) {
      setXdpVerdict({ verdict: 'ERROR', reason: err.message });
    } finally {
      setEvaluatingXdp(false);
    }
  };

  // eBPF Attack Simulation Drill
  const handleSimulateDdos = async (attackType) => {
    setEvaluatingXdp(true);
    try {
      const res = await fetch('/api/v1/kernel/simulate-ddos', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          src_ip: '198.51.100.222',
          packet_count: 300,
          attack_type: attackType
        })
      });
      const data = await res.json();
      setXdpVerdict({
        verdict: 'XDP_DROP',
        reason: `DDoS Simulation: ${data.dropped_count}/${data.packet_count} packets dropped (${data.drop_percentage}%) at line-rate.`,
        latency_us: data.mean_latency_us,
        layer: 'XDP_KERNEL_DRIVER'
      });
      fetchAllData();
    } catch (err) {
      alert(`Simulation failed: ${err.message}`);
    } finally {
      setEvaluatingXdp(false);
    }
  };

  // eBPF Block IP
  const handleBlockIp = async () => {
    if (!newBlockIp) return;
    try {
      await fetch('/api/v1/kernel/block-ip', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ ip: newBlockIp, reason: newBlockReason })
      });
      setNewBlockIp('');
      fetchAllData();
    } catch (e) {
      alert(`Failed to block IP: ${e.message}`);
    }
  };

  // Graph Streaming Evaluation
  const handleStreamEvaluate = async () => {
    setEvaluatingGraph(true);
    setGraphVerdict(null);
    try {
      const res = await fetch('/api/v1/graph/stream-evaluate', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          source_account_id: sourceAcc,
          target_account_id: targetAcc,
          amount: parseFloat(txAmount),
          currency: 'INR'
        })
      });
      const data = await res.json();
      if (!res.ok) {
        setGraphVerdict(data.detail?.graph_evaluation || { action: 'BLOCKED', reason: data.detail?.message || 'Quarantined' });
      } else {
        setGraphVerdict(data);
      }
      fetchAllData();
    } catch (err) {
      setGraphVerdict({ action: 'ERROR', reason: err.message });
    } finally {
      setEvaluatingGraph(false);
    }
  };

  // Graph Compliance Unfreeze
  const handleUnfreeze = async (accId) => {
    try {
      await fetch('/api/v1/graph/unfreeze', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          account_id: accId,
          reason: 'COMPLIANCE_KYC_AND_FLOW_JUSTIFIED',
          officer_id: 'compliance_officer_ui'
        })
      });
      fetchAllData();
    } catch (e) {
      alert(`Unfreeze failed: ${e.message}`);
    }
  };

  // Graph Reset
  const handleResetGraph = async () => {
    try {
      await fetch('/api/v1/graph/reset', { method: 'POST' });
      setGraphVerdict(null);
      fetchAllData();
    } catch (e) {
      alert(`Reset failed: ${e.message}`);
    }
  };

  // Mule Ring Drill Preset
  const applyRingPreset = async (preset) => {
    handleResetGraph();
    setGraphVerdict(null);
    if (preset === '3HOP_RING') {
      // Step 1: A -> B
      await fetch('/api/v1/graph/stream-evaluate', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ source_account_id: 'acc_ring_a', target_account_id: 'acc_ring_b', amount: 50000.0 })
      });
      // Step 2: B -> C
      await fetch('/api/v1/graph/stream-evaluate', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ source_account_id: 'acc_ring_b', target_account_id: 'acc_ring_c', amount: 49500.0 })
      });
      // Pre-fill Closing Leg: C -> A
      setSourceAcc('acc_ring_c');
      setTargetAcc('acc_ring_a');
      setTxAmount(49000.0);
    } else if (preset === '4HOP_RING') {
      await fetch('/api/v1/graph/stream-evaluate', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ source_account_id: 'acc_mule_w', target_account_id: 'acc_mule_x', amount: 100000.0 })
      });
      await fetch('/api/v1/graph/stream-evaluate', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ source_account_id: 'acc_mule_x', target_account_id: 'acc_mule_y', amount: 98500.0 })
      });
      await fetch('/api/v1/graph/stream-evaluate', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ source_account_id: 'acc_mule_y', target_account_id: 'acc_mule_z', amount: 97000.0 })
      });
      // Pre-fill Closing Leg: Z -> W
      setSourceAcc('acc_mule_z');
      setTargetAcc('acc_mule_w');
      setTxAmount(96500.0);
    } else if (preset === 'LINEAR_CLEAN') {
      setSourceAcc('acc_corp_hq');
      setTargetAcc('acc_regional_office');
      setTxAmount(25000.0);
    }
    fetchAllData();
  };

  return (
    <div className="space-y-6">
      {/* Studio Header */}
      <div className="p-6 rounded-2xl bg-gradient-to-r from-slate-900 via-indigo-950/40 to-slate-900 border border-indigo-500/30 shadow-2xl relative overflow-hidden">
        <div className="absolute top-0 right-0 w-96 h-96 bg-indigo-500/5 rounded-full blur-3xl pointer-events-none" />
        <div className="flex flex-col md:flex-row md:items-center justify-between gap-4">
          <div className="space-y-1">
            <div className="flex items-center space-x-3">
              <div className="p-2.5 rounded-xl bg-indigo-500/10 border border-indigo-500/20 text-indigo-400">
                <Cpu className="w-6 h-6 animate-pulse" />
              </div>
              <div>
                <div className="flex items-center space-x-2">
                  <h2 className="text-xl font-bold text-white tracking-tight">
                    Phase 3: Kernel Defense (eBPF/XDP) & Graph Fraud Analytics
                  </h2>
                  <span className="px-2.5 py-0.5 rounded-full bg-indigo-500/20 text-indigo-300 border border-indigo-500/30 text-xs font-mono">
                    Sub-10µs NIC Line-Rate
                  </span>
                </div>
                <p className="text-xs text-slate-400">
                  Sub-microsecond packet drops at the NIC/XDP driver boundary paired with in-stream multigraph cycle mining (&lt; 5ms) for circular mule rings.
                </p>
              </div>
            </div>
          </div>

          <div className="flex items-center space-x-2">
            <button
              onClick={() => setActiveTab('ebpf')}
              className={`px-3.5 py-2 rounded-xl text-xs font-medium transition-all flex items-center space-x-1.5 ${
                activeTab === 'ebpf'
                  ? 'bg-indigo-600 text-white shadow-lg shadow-indigo-500/20'
                  : 'bg-slate-800/80 text-slate-300 hover:bg-slate-700'
              }`}
            >
              <Cpu className="w-3.5 h-3.5" />
              <span>eBPF/XDP Kernel Layer</span>
            </button>
            <button
              onClick={() => setActiveTab('graph')}
              className={`px-3.5 py-2 rounded-xl text-xs font-medium transition-all flex items-center space-x-1.5 ${
                activeTab === 'graph'
                  ? 'bg-purple-600 text-white shadow-lg shadow-purple-500/20'
                  : 'bg-slate-800/80 text-slate-300 hover:bg-slate-700'
              }`}
            >
              <Network className="w-3.5 h-3.5" />
              <span>In-Stream Graph Fraud</span>
            </button>
            <button
              onClick={fetchAllData}
              className="p-2 rounded-xl bg-slate-800/80 hover:bg-slate-700 text-slate-300 transition-all border border-slate-700"
              title="Refresh Telemetry"
            >
              <RefreshCw className="w-4 h-4" />
            </button>
          </div>
        </div>

        {/* Global Telemetry Metrics Ribbon */}
        <div className="grid grid-cols-2 sm:grid-cols-3 lg:grid-cols-6 gap-3 mt-6">
          <div className="p-3 rounded-xl bg-slate-900/80 border border-slate-800/80">
            <div className="text-[10px] font-mono uppercase text-slate-400">XDP Packets Evaluated</div>
            <div className="text-lg font-bold text-white font-mono mt-0.5">
              {xdpTelemetry?.total_packets_received?.toLocaleString() || 0}
            </div>
            <div className="text-[10px] text-emerald-400 flex items-center space-x-1 mt-0.5">
              <span>{xdpTelemetry?.packets_passed || 0} Passed</span>
            </div>
          </div>

          <div className="p-3 rounded-xl bg-slate-900/80 border border-slate-800/80">
            <div className="text-[10px] font-mono uppercase text-slate-400">Dropped at NIC / XDP</div>
            <div className="text-lg font-bold text-rose-400 font-mono mt-0.5">
              {xdpTelemetry?.total_packets_dropped || 0}
            </div>
            <div className="text-[10px] text-rose-300 mt-0.5">
              {xdpTelemetry?.drop_rate_percentage || 0}% Drop Rate
            </div>
          </div>

          <div className="p-3 rounded-xl bg-slate-900/80 border border-slate-800/80">
            <div className="text-[10px] font-mono uppercase text-slate-400">eBPF Mean Latency</div>
            <div className="text-lg font-bold text-cyan-400 font-mono mt-0.5">
              {xdpTelemetry?.mean_evaluation_latency_us || 5.2} µs
            </div>
            <div className="text-[10px] text-slate-400 mt-0.5">SLA: &lt; 10.0 µs</div>
          </div>

          <div className="p-3 rounded-xl bg-slate-900/80 border border-slate-800/80">
            <div className="text-[10px] font-mono uppercase text-slate-400">Mule Rings Detected</div>
            <div className="text-lg font-bold text-amber-400 font-mono mt-0.5">
              {graphTelemetry?.rings_detected_count || detectedRings.length}
            </div>
            <div className="text-[10px] text-amber-300 mt-0.5">Circular Cycles</div>
          </div>

          <div className="p-3 rounded-xl bg-slate-900/80 border border-slate-800/80">
            <div className="text-[10px] font-mono uppercase text-slate-400">Frozen Accounts</div>
            <div className="text-lg font-bold text-rose-400 font-mono mt-0.5">
              {graphTelemetry?.frozen_accounts_count || quarantinedAccounts.length}
            </div>
            <div className="text-[10px] text-rose-300 mt-0.5">Compliance Hold</div>
          </div>

          <div className="p-3 rounded-xl bg-slate-900/80 border border-slate-800/80">
            <div className="text-[10px] font-mono uppercase text-slate-400">Graph Search Latency</div>
            <div className="text-lg font-bold text-purple-400 font-mono mt-0.5">
              {graphTelemetry?.mean_evaluation_latency_ms || 0.01} ms
            </div>
            <div className="text-[10px] text-slate-400 mt-0.5">SLA: &lt; 5.0 ms</div>
          </div>
        </div>
      </div>

      {/* ===================== TAB 1: eBPF / XDP Kernel Defense ===================== */}
      {activeTab === 'ebpf' && (
        <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
          {/* Left Column: Interactive Packet Inspector & Attack Drills */}
          <div className="lg:col-span-7 space-y-6">
            <div className="p-6 rounded-2xl bg-slate-900/90 border border-slate-800/80 shadow-xl space-y-5">
              <div className="flex items-center justify-between">
                <div>
                  <h3 className="text-base font-bold text-white flex items-center space-x-2">
                    <Shield className="w-4 h-4 text-indigo-400" />
                    <span>eBPF/XDP Line-Rate Packet Probe</span>
                  </h3>
                  <p className="text-xs text-slate-400">
                    Simulate network packet ingress evaluating BPF LPM blacklist and token-bucket rate limiter.
                  </p>
                </div>
                <button
                  onClick={() => setShowCSource(!showCSource)}
                  className="px-2.5 py-1 rounded-lg bg-slate-800 hover:bg-slate-700 text-indigo-300 text-xs font-mono border border-indigo-500/30 flex items-center space-x-1"
                >
                  <Terminal className="w-3.5 h-3.5" />
                  <span>{showCSource ? 'Hide C Source' : 'View XDP C Source'}</span>
                </button>
              </div>

              {/* Quick Attack Drills */}
              <div className="space-y-1.5">
                <span className="text-[11px] font-mono uppercase text-slate-400">Quick Attack Drills:</span>
                <div className="flex flex-wrap gap-2">
                  <button
                    onClick={() => {
                      setSrcIp('203.0.113.15');
                      setTcpFlags('ACK');
                    }}
                    className="px-2.5 py-1 rounded-lg bg-slate-800 hover:bg-slate-700 text-emerald-400 border border-slate-700 text-xs font-mono"
                  >
                    1. Legitimate (ACK)
                  </button>
                  <button
                    onClick={() => {
                      setSrcIp('198.51.100.44'); // Blacklisted
                      setTcpFlags('ACK');
                    }}
                    className="px-2.5 py-1 rounded-lg bg-slate-800 hover:bg-slate-700 text-rose-400 border border-slate-700 text-xs font-mono"
                  >
                    2. Blacklisted IP Drop
                  </button>
                  <button
                    onClick={() => handleSimulateDdos('SYN_FLOOD')}
                    className="px-2.5 py-1 rounded-lg bg-rose-950/40 hover:bg-rose-900/60 text-rose-300 border border-rose-500/30 text-xs font-mono flex items-center space-x-1"
                  >
                    <Flame className="w-3 h-3 text-rose-400" />
                    <span>3. SYN Flood (300 pps)</span>
                  </button>
                  <button
                    onClick={() => handleSimulateDdos('HTTP_FLOOD')}
                    className="px-2.5 py-1 rounded-lg bg-amber-950/40 hover:bg-amber-900/60 text-amber-300 border border-amber-500/30 text-xs font-mono"
                  >
                    4. Burst Rate Exceed (300 pps)
                  </button>
                </div>
              </div>

              {/* Form Inputs */}
              <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
                <div className="space-y-1.5">
                  <label className="text-xs font-mono text-slate-300">Source IPv4 Address</label>
                  <input
                    type="text"
                    value={srcIp}
                    onChange={(e) => setSrcIp(e.target.value)}
                    className="w-full px-3 py-2 rounded-xl bg-slate-950 border border-slate-700 text-white font-mono text-xs focus:border-indigo-500"
                    placeholder="e.g. 198.51.100.44"
                  />
                </div>

                <div className="space-y-1.5">
                  <label className="text-xs font-mono text-slate-300">Target Port</label>
                  <input
                    type="number"
                    value={dstPort}
                    onChange={(e) => setDstPort(e.target.value)}
                    className="w-full px-3 py-2 rounded-xl bg-slate-950 border border-slate-700 text-white font-mono text-xs focus:border-indigo-500"
                  />
                </div>

                <div className="space-y-1.5">
                  <label className="text-xs font-mono text-slate-300">TCP Flags</label>
                  <select
                    value={tcpFlags}
                    onChange={(e) => setTcpFlags(e.target.value)}
                    className="w-full px-3 py-2 rounded-xl bg-slate-950 border border-slate-700 text-white font-mono text-xs focus:border-indigo-500"
                  >
                    <option value="ACK">ACK (Established Session)</option>
                    <option value="SYN">SYN (Initial Connection Handshake)</option>
                    <option value="FIN">FIN (Graceful Close)</option>
                    <option value="RST">RST (Reset Connection)</option>
                  </select>
                </div>

                <div className="space-y-1.5">
                  <label className="text-xs font-mono text-slate-300">Payload Size (Bytes)</label>
                  <input
                    type="number"
                    value={payloadSize}
                    onChange={(e) => setPayloadSize(e.target.value)}
                    className="w-full px-3 py-2 rounded-xl bg-slate-950 border border-slate-700 text-white font-mono text-xs focus:border-indigo-500"
                  />
                </div>
              </div>

              <button
                onClick={handleInspectPacket}
                disabled={evaluatingXdp}
                className="w-full py-2.5 rounded-xl bg-gradient-to-r from-indigo-600 to-indigo-700 hover:from-indigo-500 hover:to-indigo-600 text-white font-semibold text-xs transition-all shadow-lg flex items-center justify-center space-x-2"
              >
                {evaluatingXdp ? <RefreshCw className="w-4 h-4 animate-spin" /> : <Play className="w-4 h-4" />}
                <span>Evaluate Packet at XDP Driver Hook</span>
              </button>

              {/* Result Banner */}
              {xdpVerdict && (
                <div className={`p-4 rounded-xl border transition-all ${
                  xdpVerdict.verdict === 'XDP_PASS'
                    ? 'bg-emerald-950/40 border-emerald-500/40 text-emerald-200'
                    : 'bg-rose-950/40 border-rose-500/40 text-rose-200'
                }`}>
                  <div className="flex items-center justify-between">
                    <div className="flex items-center space-x-2 font-mono font-bold text-sm">
                      {xdpVerdict.verdict === 'XDP_PASS' ? (
                        <CheckCircle2 className="w-4 h-4 text-emerald-400" />
                      ) : (
                        <XCircle className="w-4 h-4 text-rose-400" />
                      )}
                      <span>Verdict: {xdpVerdict.verdict}</span>
                    </div>
                    {xdpVerdict.latency_us && (
                      <span className="text-xs font-mono px-2 py-0.5 rounded bg-slate-900 border border-slate-700 text-slate-300">
                        {xdpVerdict.latency_us.toFixed(2)} µs
                      </span>
                    )}
                  </div>
                  <div className="text-xs mt-1.5 text-slate-300 font-mono">
                    {xdpVerdict.reason}
                  </div>
                  <div className="text-[10px] text-slate-400 font-mono mt-1">
                    Layer: {xdpVerdict.layer || 'XDP_KERNEL_DRIVER'} • Action Code: {xdpVerdict.action_code || (xdpVerdict.verdict === 'XDP_PASS' ? 2 : 1)}
                  </div>
                </div>
              )}

              {/* C Source Code Drawer */}
              {showCSource && (
                <div className="p-4 rounded-xl bg-slate-950 border border-slate-800 text-[11px] font-mono text-slate-300 space-y-2 overflow-x-auto">
                  <div className="flex items-center justify-between text-indigo-400 font-bold border-b border-slate-800 pb-1">
                    <span>Linux eBPF C Source (`paypulse_xdp_firewall.c`)</span>
                    <span>SEC("xdp")</span>
                  </div>
                  <pre className="text-slate-400 leading-relaxed max-h-60 overflow-y-auto">
{`SEC("xdp")
int xdp_paypulse_firewall(struct xdp_md *ctx) {
    void *data_end = (void *)(long)ctx->data_end;
    void *data = (void *)(long)ctx->data;

    struct ethhdr *eth = data;
    if ((void *)(eth + 1) > data_end) return XDP_DROP;

    struct iphdr *ip = (void *)(eth + 1);
    if ((void *)(ip + 1) > data_end) return XDP_DROP;

    // 1. LPM Blacklist map check
    __u64 *bl = bpf_map_lookup_elem(&ip_blacklist_map, &ip->saddr);
    if (bl) return XDP_DROP;

    // 2. Token-bucket rate limiting per IP
    struct rate_limit_val *rl = bpf_map_lookup_elem(&rate_limit_map, &ip->saddr);
    if (rl && rl->tokens == 0) return XDP_DROP;

    return XDP_PASS;
}`}
                  </pre>
                </div>
              )}
            </div>
          </div>

          {/* Right Column: BPF Blacklist Map & Drop Breakdown */}
          <div className="lg:col-span-5 space-y-6">
            {/* Dynamic IP Blacklist Manager */}
            <div className="p-6 rounded-2xl bg-slate-900/90 border border-slate-800/80 shadow-xl space-y-4">
              <h3 className="text-base font-bold text-white flex items-center space-x-2">
                <Lock className="w-4 h-4 text-rose-400" />
                <span>BPF LPM Blacklist Map</span>
              </h3>
              <p className="text-xs text-slate-400">
                Synchronized with the kernel eBPF LPM trie map for instant sub-microsecond dropping.
              </p>

              <div className="space-y-2">
                <div className="flex gap-2">
                  <input
                    type="text"
                    value={newBlockIp}
                    onChange={(e) => setNewBlockIp(e.target.value)}
                    placeholder="IP or CIDR (e.g. 198.51.100.0/24)"
                    className="flex-1 px-3 py-1.5 rounded-xl bg-slate-950 border border-slate-700 text-white font-mono text-xs focus:border-rose-500"
                  />
                  <button
                    onClick={handleBlockIp}
                    className="px-3 py-1.5 rounded-xl bg-rose-600 hover:bg-rose-500 text-white font-semibold text-xs font-mono"
                  >
                    Block
                  </button>
                </div>
              </div>

              {/* Blacklist Table */}
              <div className="space-y-2 max-h-56 overflow-y-auto">
                {xdpTelemetry?.blacklist_entries_count > 0 ? (
                  <div className="space-y-1.5 font-mono text-xs">
                    <div className="p-2 rounded-lg bg-slate-950/70 border border-slate-800 flex items-center justify-between">
                      <div>
                        <span className="text-rose-400 font-bold">198.51.100.44</span>
                        <span className="text-[10px] text-slate-500 block">KNOWN_BOTNET_C2</span>
                      </div>
                      <span className="text-[10px] px-2 py-0.5 rounded bg-rose-950 text-rose-300 border border-rose-800/40">
                        BPF Active
                      </span>
                    </div>
                    <div className="p-2 rounded-lg bg-slate-950/70 border border-slate-800 flex items-center justify-between">
                      <div>
                        <span className="text-rose-400 font-bold">10.99.0.0/24</span>
                        <span className="text-[10px] text-slate-500 block">SUSPICIOUS_DATACENTER_CIDR</span>
                      </div>
                      <span className="text-[10px] px-2 py-0.5 rounded bg-rose-950 text-rose-300 border border-rose-800/40">
                        LPM Trie
                      </span>
                    </div>
                  </div>
                ) : (
                  <div className="text-xs text-slate-500 font-mono text-center py-4">No active blacklist rules</div>
                )}
              </div>
            </div>

            {/* Drop Breakdown Card */}
            <div className="p-6 rounded-2xl bg-slate-900/90 border border-slate-800/80 shadow-xl space-y-3">
              <h4 className="text-xs font-mono uppercase text-slate-400">XDP Kernel Drop Breakdown</h4>
              <div className="space-y-2 text-xs font-mono">
                <div className="flex justify-between items-center py-1 border-b border-slate-800">
                  <span className="text-slate-300">LPM Blacklist Hits:</span>
                  <span className="text-rose-400 font-bold">{xdpTelemetry?.drop_breakdown?.blacklist_lpm || 0}</span>
                </div>
                <div className="flex justify-between items-center py-1 border-b border-slate-800">
                  <span className="text-slate-300">Token Bucket Overruns:</span>
                  <span className="text-amber-400 font-bold">{xdpTelemetry?.drop_breakdown?.rate_limit_token_bucket || 0}</span>
                </div>
                <div className="flex justify-between items-center py-1 border-b border-slate-800">
                  <span className="text-slate-300">TCP SYN Floods Mitigated:</span>
                  <span className="text-purple-400 font-bold">{xdpTelemetry?.drop_breakdown?.tcp_syn_flood || 0}</span>
                </div>
                <div className="flex justify-between items-center py-1">
                  <span className="text-slate-300">Malformed Headers:</span>
                  <span className="text-slate-400 font-bold">{xdpTelemetry?.drop_breakdown?.malformed_header || 0}</span>
                </div>
              </div>
            </div>
          </div>
        </div>
      )}

      {/* ===================== TAB 2: In-Stream Graph Fraud Analytics ===================== */}
      {activeTab === 'graph' && (
        <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
          {/* Left Column: Interactive Stream Ingress & Drills */}
          <div className="lg:col-span-7 space-y-6">
            <div className="p-6 rounded-2xl bg-slate-900/90 border border-slate-800/80 shadow-xl space-y-5">
              <div className="flex items-center justify-between">
                <div>
                  <h3 className="text-base font-bold text-white flex items-center space-x-2">
                    <Network className="w-4 h-4 text-purple-400" />
                    <span>In-Stream Graph Cycle Mining & Mule Ring Quarantine</span>
                  </h3>
                  <p className="text-xs text-slate-400">
                    DFS traversal searching for circular laundering loops (v &rarr; u, k &le; 6) with flow symmetry &ge; 0.90.
                  </p>
                </div>
                <button
                  onClick={handleResetGraph}
                  className="px-2.5 py-1 rounded-lg bg-slate-800 hover:bg-slate-700 text-slate-300 text-xs font-mono border border-slate-700"
                >
                  Clear Graph
                </button>
              </div>

              {/* Quick Preset Drills */}
              <div className="space-y-1.5">
                <span className="text-[11px] font-mono uppercase text-slate-400">Fraud Ring Drill Scenarios:</span>
                <div className="flex flex-wrap gap-2">
                  <button
                    onClick={() => applyRingPreset('3HOP_RING')}
                    className="px-2.5 py-1 rounded-lg bg-rose-950/40 hover:bg-rose-900/60 text-rose-300 border border-rose-500/30 text-xs font-mono"
                  >
                    1. 3-Hop Mule Ring (A-B-C-A)
                  </button>
                  <button
                    onClick={() => applyRingPreset('4HOP_RING')}
                    className="px-2.5 py-1 rounded-lg bg-purple-950/40 hover:bg-purple-900/60 text-purple-300 border border-purple-500/30 text-xs font-mono"
                  >
                    2. 4-Hop Ring (W-X-Y-Z-W)
                  </button>
                  <button
                    onClick={() => applyRingPreset('LINEAR_CLEAN')}
                    className="px-2.5 py-1 rounded-lg bg-emerald-950/40 hover:bg-emerald-900/60 text-emerald-300 border border-emerald-500/30 text-xs font-mono"
                  >
                    3. Acyclic Clean Payout
                  </button>
                </div>
              </div>

              {/* Ingress Stream Form */}
              <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
                <div className="space-y-1.5">
                  <label className="text-xs font-mono text-slate-300">Source Account ID</label>
                  <input
                    type="text"
                    value={sourceAcc}
                    onChange={(e) => setSourceAcc(e.target.value)}
                    className="w-full px-3 py-2 rounded-xl bg-slate-950 border border-slate-700 text-white font-mono text-xs focus:border-purple-500"
                  />
                </div>

                <div className="space-y-1.5">
                  <label className="text-xs font-mono text-slate-300">Target Account ID</label>
                  <input
                    type="text"
                    value={targetAcc}
                    onChange={(e) => setTargetAcc(e.target.value)}
                    className="w-full px-3 py-2 rounded-xl bg-slate-950 border border-slate-700 text-white font-mono text-xs focus:border-purple-500"
                  />
                </div>

                <div className="space-y-1.5 sm:col-span-2">
                  <label className="text-xs font-mono text-slate-300">Transfer Amount (INR)</label>
                  <input
                    type="number"
                    value={txAmount}
                    onChange={(e) => setTxAmount(e.target.value)}
                    className="w-full px-3 py-2 rounded-xl bg-slate-950 border border-slate-700 text-white font-mono text-xs focus:border-purple-500"
                  />
                </div>
              </div>

              <button
                onClick={handleStreamEvaluate}
                disabled={evaluatingGraph}
                className="w-full py-2.5 rounded-xl bg-gradient-to-r from-purple-600 to-indigo-600 hover:from-purple-500 hover:to-indigo-500 text-white font-semibold text-xs transition-all shadow-lg flex items-center justify-center space-x-2"
              >
                {evaluatingGraph ? <RefreshCw className="w-4 h-4 animate-spin" /> : <Play className="w-4 h-4" />}
                <span>Evaluate Transaction in Multigraph</span>
              </button>

              {/* Graph Result Banner */}
              {graphVerdict && (
                <div className={`p-4 rounded-xl border transition-all ${
                  graphVerdict.action === 'ALLOW_SETTLEMENT'
                    ? 'bg-emerald-950/40 border-emerald-500/40 text-emerald-200'
                    : 'bg-rose-950/40 border-rose-500/40 text-rose-200'
                }`}>
                  <div className="flex items-center justify-between">
                    <div className="flex items-center space-x-2 font-mono font-bold text-sm">
                      {graphVerdict.action === 'ALLOW_SETTLEMENT' ? (
                        <CheckCircle2 className="w-4 h-4 text-emerald-400" />
                      ) : (
                        <ShieldAlert className="w-4 h-4 text-rose-400" />
                      )}
                      <span>Action: {graphVerdict.action}</span>
                    </div>
                    {graphVerdict.evaluation_latency_ms && (
                      <span className="text-xs font-mono px-2 py-0.5 rounded bg-slate-900 border border-slate-700 text-slate-300">
                        {graphVerdict.evaluation_latency_ms.toFixed(3)} ms
                      </span>
                    )}
                  </div>

                  {graphVerdict.ring_detected && graphVerdict.detected_cycle && (
                    <div className="mt-3 space-y-1.5 text-xs font-mono bg-slate-950/80 p-3 rounded-lg border border-rose-500/30">
                      <div className="text-rose-400 font-bold">Mule Ring Discovered: {graphVerdict.detected_cycle.ring_id}</div>
                      <div className="text-slate-300">
                        Sequence: {graphVerdict.detected_cycle.ordered_accounts?.join(' → ')}
                      </div>
                      <div className="flex items-center space-x-3 text-[11px] text-slate-400 mt-1">
                        <span>Hops: {graphVerdict.detected_cycle.hop_count}</span>
                        <span>Flow Symmetry: {(graphVerdict.detected_cycle.recirculation_ratio * 100).toFixed(1)}%</span>
                        <span>Risk Score: {graphVerdict.detected_cycle.risk_score}</span>
                      </div>
                    </div>
                  )}

                  {graphVerdict.status === 'BLOCKED_FROZEN_ACCOUNT' && (
                    <div className="mt-2 text-xs text-rose-300 font-mono">
                      {graphVerdict.reason}
                    </div>
                  )}
                </div>
              )}
            </div>
          </div>

          {/* Right Column: Quarantined Accounts & Compliance Unfreeze */}
          <div className="lg:col-span-5 space-y-6">
            <div className="p-6 rounded-2xl bg-slate-900/90 border border-slate-800/80 shadow-xl space-y-4">
              <div className="flex items-center justify-between">
                <h3 className="text-base font-bold text-white flex items-center space-x-2">
                  <Lock className="w-4 h-4 text-rose-400" />
                  <span>Quarantined Accounts ({quarantinedAccounts.length})</span>
                </h3>
                <span className="text-[10px] font-mono px-2 py-0.5 rounded bg-rose-500/10 text-rose-300 border border-rose-500/20">
                  Automated Freeze
                </span>
              </div>
              <p className="text-xs text-slate-400">
                Accounts locked immediately upon ring detection. Transfers from frozen accounts are rejected.
              </p>

              {/* Quarantined List */}
              <div className="space-y-2 max-h-72 overflow-y-auto">
                {quarantinedAccounts.length > 0 ? (
                  quarantinedAccounts.map((acc, idx) => (
                    <div key={idx} className="p-3 rounded-xl bg-slate-950/70 border border-rose-500/20 flex items-center justify-between text-xs font-mono">
                      <div className="space-y-0.5">
                        <span className="text-rose-400 font-bold">{acc.account_id}</span>
                        <span className="text-[10px] text-slate-500 block truncate max-w-[200px]">
                          {acc.quarantine_reason || 'MULE_RING_DETECTED'}
                        </span>
                      </div>
                      <button
                        onClick={() => handleUnfreeze(acc.account_id)}
                        className="px-2.5 py-1 rounded-lg bg-emerald-950/50 hover:bg-emerald-900 text-emerald-300 border border-emerald-500/30 text-[11px] font-medium transition-all"
                      >
                        Unfreeze
                      </button>
                    </div>
                  ))
                ) : (
                  <div className="p-6 text-center text-xs text-slate-500 font-mono">
                    Zero accounts currently frozen. All nodes active.
                  </div>
                )}
              </div>
            </div>

            {/* Detected Rings History */}
            <div className="p-6 rounded-2xl bg-slate-900/90 border border-slate-800/80 shadow-xl space-y-3">
              <h4 className="text-xs font-mono uppercase text-slate-400">Detected Rings History ({detectedRings.length})</h4>
              <div className="space-y-2 max-h-48 overflow-y-auto text-xs font-mono">
                {detectedRings.length > 0 ? (
                  detectedRings.slice().reverse().map((ring, idx) => (
                    <div key={idx} className="p-2.5 rounded-lg bg-slate-950/60 border border-slate-800 space-y-1">
                      <div className="flex justify-between items-center text-amber-300 font-bold">
                        <span>{ring.ring_id}</span>
                        <span className="text-[10px] text-rose-400">Score: {ring.risk_score}</span>
                      </div>
                      <div className="text-[10px] text-slate-400 truncate">
                        {ring.ordered_accounts?.join(' → ')}
                      </div>
                      <div className="text-[10px] text-slate-500 flex justify-between">
                        <span>Symmetry: {(ring.recirculation_ratio * 100).toFixed(1)}%</span>
                        <span>{ring.hop_count} hops</span>
                      </div>
                    </div>
                  ))
                ) : (
                  <div className="text-center text-xs text-slate-500 py-3 font-mono">
                    No circular rings detected yet
                  </div>
                )}
              </div>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
