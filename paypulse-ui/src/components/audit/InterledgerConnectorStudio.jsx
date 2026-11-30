import React, { useState, useEffect } from 'react';
import { 
  Network, 
  Key, 
  Lock, 
  Unlock, 
  Clock, 
  CheckCircle2, 
  AlertTriangle, 
  RefreshCw, 
  ArrowRight, 
  ShieldCheck, 
  Zap, 
  DollarSign, 
  Building2, 
  Sparkles,
  FastForward,
  ChevronRight,
  Layers,
  Fingerprint
} from 'lucide-react';

export default function InterledgerConnectorStudio() {
  const [packets, setPackets] = useState([]);
  const [selectedPacketId, setSelectedPacketId] = useState('ILP-PACKET-1002');
  const [loading, setLoading] = useState(false);
  const [actionMessage, setActionMessage] = useState(null);

  // New Transfer Form State
  const [originator, setOriginator] = useState('g.us.treasury.corp');
  const [destination, setDestination] = useState('g.uk.supplier.london');
  const [amount, setAmount] = useState(15000);
  const [sourceCurrency, setSourceCurrency] = useState('USD');
  const [destinationCurrency, setDestinationCurrency] = useState('GBP');

  useEffect(() => {
    fetchPackets();
  }, []);

  const fetchPackets = async () => {
    try {
      const res = await fetch('http://localhost:8080/api/v1/ilp/packets');
      if (res.ok) {
        const data = await res.json();
        setPackets(data);
      }
    } catch (err) {
      console.error('Failed to fetch ILP packets:', err);
    }
  };

  const selectedPacket = packets.find(p => p.packetId === selectedPacketId) || packets[0] || {
    packetId: 'ILP-PACKET-1002',
    originatorAddress: 'g.us.treasury.corp',
    destinationAddress: 'g.uk.supplier.london',
    conditionHashHex: 'e5e83d42e6fb3e32bf43f460467544bbebb379f3dc08551426ddbd6da541fa3b',
    preimageHex: '37f8a9e01bc4d7890fe3218765432109fedcba9876543210abcdef0123456789',
    totalSourceAmount: 25000.00,
    sourceCurrency: 'USD',
    destinationAmount: 19605.25,
    destinationCurrency: 'GBP',
    totalConnectorFees: 43.38,
    status: 'PREPARED',
    hops: []
  };

  // Prepare Transfer Handler
  const handlePrepareTransfer = async (e) => {
    e.preventDefault();
    setLoading(true);
    setActionMessage(null);
    try {
      const res = await fetch('http://localhost:8080/api/v1/ilp/transfer/prepare', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          originatorAddress: originator,
          destinationAddress: destination,
          amount: parseFloat(amount),
          sourceCurrency,
          destinationCurrency
        })
      });
      if (res.ok) {
        const data = await res.json();
        setActionMessage({
          type: 'success',
          text: `Prepared ILP Packet ${data.packetId}! Locked ${data.hops.length} HTLCs across ledgers with cascading timelocks.`
        });
        setSelectedPacketId(data.packetId);
        fetchPackets();
      } else {
        const err = await res.json();
        setActionMessage({ type: 'error', text: err.message || 'Failed to prepare ILP transfer' });
      }
    } catch (err) {
      setActionMessage({ type: 'error', text: err.message });
    } finally {
      setLoading(false);
    }
  };

  // Fulfill Transfer Handler (Reveal Secret)
  const handleFulfillTransfer = async () => {
    if (!selectedPacket || !selectedPacket.preimageHex) return;
    setLoading(true);
    try {
      const res = await fetch('http://localhost:8080/api/v1/ilp/transfer/fulfill', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          packetId: selectedPacket.packetId,
          preimageHex: selectedPacket.preimageHex
        })
      });
      if (res.ok) {
        const data = await res.json();
        setActionMessage({
          type: 'success',
          text: `Cryptographic Condition Met! Pre-image revealed; packet ${data.packetId} atomically fulfilled across ${data.hops.length} hops!`
        });
        fetchPackets();
      } else {
        const err = await res.json();
        setActionMessage({ type: 'error', text: err.message || 'Failed to fulfill ILP transfer' });
      }
    } catch (err) {
      setActionMessage({ type: 'error', text: err.message });
    } finally {
      setLoading(false);
    }
  };

  // Fast-Forward Time (+4 hours to test expiry refund)
  const handleAdvanceTime = async () => {
    setLoading(true);
    try {
      const res = await fetch('http://localhost:8080/api/v1/ilp/time/advance?deltaMs=14400000', {
        method: 'POST'
      });
      if (res.ok) {
        const data = await res.json();
        setActionMessage({
          type: 'warning',
          text: `Fast-Forwarded simulated time by +4.0 Hours. Timelock sweep executed: ${data.refundedPacketsCount} packets refunded back to originators.`
        });
        fetchPackets();
      }
    } catch (err) {
      setActionMessage({ type: 'error', text: err.message });
    } finally {
      setLoading(false);
    }
  };

  // Reset demo
  const handleReset = async () => {
    setLoading(true);
    try {
      const res = await fetch('http://localhost:8080/api/v1/ilp/reset', { method: 'POST' });
      if (res.ok) {
        setActionMessage({ type: 'info', text: 'Reset Interledger engine to baseline state (1 Fulfilled, 1 Locked).' });
        setSelectedPacketId('ILP-PACKET-1002');
        fetchPackets();
      }
    } catch (err) {
      setActionMessage({ type: 'error', text: err.message });
    } finally {
      setLoading(false);
    }
  };

  const getStatusBadge = (status) => {
    switch (status) {
      case 'FULFILLED':
        return <span className="inline-flex items-center gap-1.5 px-3 py-1 rounded-full text-xs font-semibold bg-emerald-500/10 text-emerald-400 border border-emerald-500/30"><CheckCircle2 className="w-3.5 h-3.5" /> Fulfilled</span>;
      case 'PREPARED':
      case 'LOCKED':
        return <span className="inline-flex items-center gap-1.5 px-3 py-1 rounded-full text-xs font-semibold bg-cyan-500/10 text-cyan-400 border border-cyan-500/30 animate-pulse"><Lock className="w-3.5 h-3.5" /> HTLC Locked</span>;
      case 'EXPIRED_REFUNDED':
        return <span className="inline-flex items-center gap-1.5 px-3 py-1 rounded-full text-xs font-semibold bg-amber-500/10 text-amber-400 border border-amber-500/30"><AlertTriangle className="w-3.5 h-3.5" /> Expired & Refunded</span>;
      default:
        return <span className="px-2.5 py-1 rounded-full text-xs font-semibold bg-slate-800 text-slate-300">{status}</span>;
    }
  };

  return (
    <div className="bg-slate-900 border border-slate-800 rounded-xl p-6 mb-8 text-slate-100 shadow-2xl relative overflow-hidden">
      {/* Top Accent Gradient */}
      <div className="absolute top-0 left-0 right-0 h-1 bg-gradient-to-r from-purple-500 via-cyan-500 to-emerald-500" />

      {/* Header */}
      <div className="flex flex-col lg:flex-row lg:items-center justify-between gap-4 pb-6 border-b border-slate-800">
        <div>
          <div className="flex items-center gap-3">
            <div className="p-2.5 bg-purple-500/10 border border-purple-500/20 rounded-xl text-purple-400">
              <Network className="w-6 h-6" />
            </div>
            <div>
              <div className="flex items-center gap-2">
                <h2 className="text-xl font-bold text-white tracking-tight">Cross-Chain Atomic Settlement & Interledger (ILP) Connector</h2>
                <span className="px-2.5 py-0.5 rounded text-[10px] font-mono font-bold uppercase bg-gradient-to-r from-purple-500 to-cyan-500 text-white tracking-wider">W3C / RFC 4204</span>
                <span className="px-2 py-0.5 rounded text-[10px] font-mono bg-slate-800 text-slate-300 border border-slate-700">HTLC Engine</span>
              </div>
              <p className="text-xs text-slate-400 mt-1">
                Trustless multi-hop payments across heterogeneous banking ledgers & CBDCs using Hash Time-Locked Contracts and SHA-256 pre-images
              </p>
            </div>
          </div>
        </div>

        {/* Global Toolbar */}
        <div className="flex flex-wrap items-center gap-2">
          {selectedPacket && selectedPacket.status === 'PREPARED' && (
            <button
              onClick={handleFulfillTransfer}
              disabled={loading}
              className="flex items-center gap-1.5 px-3.5 py-1.5 rounded-lg text-xs font-bold bg-emerald-600 hover:bg-emerald-500 text-white shadow-lg shadow-emerald-600/20 transition-all"
            >
              <Unlock className="w-3.5 h-3.5" /> Reveal Pre-Image & Settle Atomically
            </button>
          )}
          <button
            onClick={handleAdvanceTime}
            disabled={loading}
            className="flex items-center gap-1.5 px-3 py-1.5 rounded-lg text-xs font-semibold bg-amber-500/10 text-amber-400 border border-amber-500/30 hover:bg-amber-500/20 transition-colors"
          >
            <FastForward className="w-3.5 h-3.5" /> Fast-Forward +4h (Expiry Test)
          </button>
          <button
            onClick={handleReset}
            disabled={loading}
            className="flex items-center gap-1.5 px-3 py-1.5 rounded-lg text-xs font-semibold bg-slate-800 text-slate-300 border border-slate-700 hover:bg-slate-700 transition-colors"
          >
            <RefreshCw className="w-3.5 h-3.5" /> Reset
          </button>
        </div>
      </div>

      {/* Action Notification Banner */}
      {actionMessage && (
        <div className={`mt-4 p-3 rounded-lg border text-xs flex items-center justify-between animate-fadeIn ${
          actionMessage.type === 'success' ? 'bg-emerald-500/10 border-emerald-500/30 text-emerald-300' :
          actionMessage.type === 'warning' ? 'bg-amber-500/10 border-amber-500/30 text-amber-300' :
          actionMessage.type === 'error' ? 'bg-rose-500/10 border-rose-500/30 text-rose-300' :
          'bg-cyan-500/10 border-cyan-500/30 text-cyan-300'
        }`}>
          <div className="flex items-center gap-2">
            <Sparkles className="w-4 h-4 shrink-0" />
            <span>{actionMessage.text}</span>
          </div>
          <button onClick={() => setActionMessage(null)} className="text-slate-400 hover:text-white font-bold text-sm ml-2">&times;</button>
        </div>
      )}

      {/* Packet Selector Pills */}
      <div className="mt-6 flex flex-wrap items-center gap-2">
        <span className="text-xs font-semibold text-slate-400 mr-2">Interledger Packet:</span>
        {packets.map(p => (
          <button
            key={p.packetId}
            onClick={() => setSelectedPacketId(p.packetId)}
            className={`px-3 py-1.5 rounded-lg text-xs font-medium border transition-all flex items-center gap-2 ${
              p.packetId === selectedPacket.packetId
                ? 'bg-slate-800 border-purple-500 text-white shadow-md shadow-purple-500/10'
                : 'bg-slate-900/60 border-slate-800 text-slate-400 hover:border-slate-700 hover:text-slate-200'
            }`}
          >
            <Layers className="w-3.5 h-3.5" />
            <span>{p.packetId}</span>
            <span className="text-[10px] font-mono px-1.5 py-0.5 rounded bg-slate-950 text-slate-400 border border-slate-800">
              {p.sourceCurrency} → {p.destinationCurrency}
            </span>
          </button>
        ))}
      </div>

      {/* Visual Multi-Hop Route Flow Diagram */}
      <div className="mt-4 bg-slate-950/70 border border-slate-800 rounded-xl p-5">
        <div className="flex items-center justify-between pb-3 border-b border-slate-800/80 mb-4">
          <div className="flex items-center gap-2">
            <Network className="w-4 h-4 text-purple-400" />
            <h3 className="text-sm font-bold text-white">
              Multi-Hop HTLC Routing Path ({selectedPacket.hops ? selectedPacket.hops.length : 0} Hops)
            </h3>
          </div>
          <div className="flex items-center gap-2">
            {getStatusBadge(selectedPacket.status)}
          </div>
        </div>

        {/* Hops Visualization Container */}
        <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
          {selectedPacket.hops && selectedPacket.hops.map((hop, idx) => {
            const isFulfilled = hop.status === 'FULFILLED';
            const isLocked = hop.status === 'LOCKED';
            const isExpired = hop.status === 'EXPIRED_REFUNDED';
            const remainingSec = Math.max(0, Math.floor((hop.timelockEpochMs - Date.now()) / 1000));
            const hoursLeft = (remainingSec / 3600).toFixed(1);

            return (
              <div 
                key={hop.contractId}
                className={`relative rounded-xl p-4 border transition-all ${
                  isFulfilled ? 'bg-emerald-950/20 border-emerald-500/40' :
                  isLocked ? 'bg-cyan-950/20 border-cyan-500/40 shadow-sm shadow-cyan-500/10' :
                  'bg-amber-950/20 border-amber-500/40'
                }`}
              >
                {/* Hop Header */}
                <div className="flex items-center justify-between text-xs mb-2">
                  <span className="font-bold text-slate-300 flex items-center gap-1.5">
                    <span className="w-5 h-5 rounded-full bg-slate-800 flex items-center justify-center text-[10px] font-mono text-purple-400">
                      {hop.hopIndex}
                    </span>
                    {hop.ledgerId}
                  </span>
                  <span className="text-[10px] font-mono font-semibold px-2 py-0.5 rounded bg-slate-900 border border-slate-700 text-slate-300">
                    {hop.contractId}
                  </span>
                </div>

                {/* Sender -> Receiver */}
                <div className="my-3 py-2 px-2.5 rounded-lg bg-slate-900/80 border border-slate-800 text-[11px] font-mono">
                  <div className="flex items-center justify-between text-slate-400">
                    <span>From:</span>
                    <span className="text-white font-semibold truncate max-w-[130px]">{hop.senderAddress}</span>
                  </div>
                  <div className="flex items-center justify-center my-1 text-slate-600">
                    <ArrowRight className="w-3.5 h-3.5" />
                  </div>
                  <div className="flex items-center justify-between text-slate-400">
                    <span>To:</span>
                    <span className="text-purple-300 font-semibold truncate max-w-[130px]">{hop.receiverAddress}</span>
                  </div>
                </div>

                {/* Amount & Currency */}
                <div className="flex items-center justify-between text-xs font-mono pt-2 border-t border-slate-800/80">
                  <span className="text-slate-400">Locked Collateral:</span>
                  <span className="text-white font-bold text-sm">
                    {parseFloat(hop.lockedAmount).toLocaleString()} {hop.currency}
                  </span>
                </div>

                {/* Timelock Countdown */}
                <div className="flex items-center justify-between text-[11px] font-mono mt-2">
                  <span className="text-slate-500 flex items-center gap-1">
                    <Clock className="w-3 h-3" /> Timelock (T{hop.hopIndex}):
                  </span>
                  <span className={`font-semibold ${isExpired ? 'text-amber-400' : 'text-cyan-400'}`}>
                    {isExpired ? 'EXPIRED' : `${hoursLeft}h safety buffer`}
                  </span>
                </div>

                {/* Status Footer */}
                <div className="mt-3 pt-2 border-t border-slate-800/60 flex items-center justify-between">
                  <span className="text-[10px] text-slate-500">Connector Fee: {parseFloat(hop.connectorFee) > 0 ? `${hop.connectorFee} ${hop.currency}` : 'None'}</span>
                  <div>{getStatusBadge(hop.status)}</div>
                </div>
              </div>
            );
          })}
        </div>
      </div>

      {/* Cryptographic Pre-Image & SHA-256 Condition Vault */}
      <div className="mt-6 bg-slate-950/70 border border-slate-800 rounded-xl p-5">
        <div className="flex items-center justify-between pb-3 border-b border-slate-800/80 mb-3">
          <div className="flex items-center gap-2">
            <Fingerprint className="w-4 h-4 text-cyan-400" />
            <h3 className="text-sm font-bold text-white">Cryptographic Condition & Pre-Image Vault</h3>
          </div>
          <span className="text-xs font-mono text-emerald-400 flex items-center gap-1">
            <ShieldCheck className="w-3.5 h-3.5" /> RFC 4204 Solvency Guarantee
          </span>
        </div>

        <div className="grid grid-cols-1 lg:grid-cols-2 gap-4">
          {/* SHA-256 Condition Hash */}
          <div className="bg-slate-900/90 border border-slate-800 rounded-lg p-3">
            <div className="flex items-center justify-between text-xs font-semibold text-slate-400 mb-1">
              <span className="flex items-center gap-1.5"><Lock className="w-3.5 h-3.5 text-amber-400" /> Published Condition Hash H = SHA-256(S)</span>
              <span className="text-[10px] font-mono text-slate-500">Public Condition</span>
            </div>
            <div className="p-2 rounded bg-slate-950 border border-slate-800 text-[11px] font-mono text-amber-300 break-all select-all">
              {selectedPacket.conditionHashHex}
            </div>
            <p className="text-[10px] text-slate-500 mt-1">
              Escrowed by all intermediate hops. Collateral unlocked only if matching pre-image is presented.
            </p>
          </div>

          {/* 32-Byte Secret Pre-Image */}
          <div className="bg-slate-900/90 border border-slate-800 rounded-lg p-3">
            <div className="flex items-center justify-between text-xs font-semibold text-slate-400 mb-1">
              <span className="flex items-center gap-1.5"><Key className="w-3.5 h-3.5 text-purple-400" /> Secret Pre-Image (S)</span>
              <span className="text-[10px] font-mono text-slate-500">Beneficiary Secret</span>
            </div>
            <div className="p-2 rounded bg-slate-950 border border-slate-800 text-[11px] font-mono text-purple-300 break-all select-all">
              {selectedPacket.preimageHex || 'Hidden until beneficiary reveals to claim'}
            </div>
            <p className="text-[10px] text-slate-500 mt-1">
              Held exclusively by the beneficiary until ready to settle. Revelation triggers instant reverse settlement.
            </p>
          </div>
        </div>
      </div>

      {/* Initiation Drawer + All Packets Ledger */}
      <div className="grid grid-cols-1 lg:grid-cols-12 gap-6 mt-6">
        {/* Form: Prepare Transfer (5 cols) */}
        <div className="lg:col-span-5 bg-slate-950/60 border border-slate-800 rounded-xl p-5">
          <div className="flex items-center justify-between pb-3 border-b border-slate-800/80 mb-4">
            <h3 className="text-sm font-bold text-white flex items-center gap-2">
              <Zap className="w-4 h-4 text-purple-400" />
              Prepare Cross-Ledger Transfer
            </h3>
            <span className="text-[11px] font-mono text-slate-400">Cascading HTLC</span>
          </div>

          <form onSubmit={handlePrepareTransfer} className="space-y-4">
            <div>
              <label className="block text-[11px] font-medium text-slate-400 mb-1">Originator Address</label>
              <input
                type="text"
                value={originator}
                onChange={(e) => setOriginator(e.target.value)}
                className="w-full bg-slate-900 border border-slate-700 rounded-lg px-3 py-2 text-xs text-white font-mono focus:outline-none focus:border-purple-500"
              />
            </div>

            <div>
              <label className="block text-[11px] font-medium text-slate-400 mb-1">Destination ILP Address</label>
              <input
                type="text"
                value={destination}
                onChange={(e) => setDestination(e.target.value)}
                className="w-full bg-slate-900 border border-slate-700 rounded-lg px-3 py-2 text-xs text-white font-mono focus:outline-none focus:border-purple-500"
              />
            </div>

            <div className="grid grid-cols-2 gap-3">
              <div>
                <label className="block text-[11px] font-medium text-slate-400 mb-1">Amount</label>
                <input
                  type="number"
                  min="100"
                  step="500"
                  value={amount}
                  onChange={(e) => setAmount(e.target.value)}
                  className="w-full bg-slate-900 border border-slate-700 rounded-lg px-3 py-2 text-xs text-white font-mono focus:outline-none focus:border-purple-500"
                />
              </div>

              <div>
                <label className="block text-[11px] font-medium text-slate-400 mb-1">Corridor</label>
                <select
                  value={`${sourceCurrency}-${destinationCurrency}`}
                  onChange={(e) => {
                    const [src, dst] = e.target.value.split('-');
                    setSourceCurrency(src);
                    setDestinationCurrency(dst);
                  }}
                  className="w-full bg-slate-900 border border-slate-700 rounded-lg px-3 py-2 text-xs text-white focus:outline-none focus:border-purple-500"
                >
                  <option value="USD-GBP">USD → GBP (Titan → Apex)</option>
                  <option value="USD-INR">USD → INR (Zenith)</option>
                  <option value="USD-EUR">USD → EUR (Titan)</option>
                </select>
              </div>
            </div>

            <div className="bg-slate-900/90 border border-slate-800 rounded-lg p-3 text-[11px] font-mono space-y-1.5">
              <div className="flex justify-between text-slate-400">
                <span>Hop Timelocks:</span>
                <span className="text-cyan-400 font-semibold">T1 (3h) &gt; T2 (2h) &gt; T3 (1h)</span>
              </div>
              <div className="flex justify-between text-slate-400">
                <span>Est. Intermediary Fees:</span>
                <span className="text-white font-semibold">~0.18% total</span>
              </div>
            </div>

            <button
              type="submit"
              disabled={loading}
              className="w-full py-2.5 rounded-lg text-xs font-bold text-white bg-purple-600 hover:bg-purple-500 shadow-lg shadow-purple-600/20 transition-all"
            >
              Prepare Multi-Hop Packet & Lock Escrow
            </button>
          </form>
        </div>

        {/* All Packets Table (7 cols) */}
        <div className="lg:col-span-7 bg-slate-950/60 border border-slate-800 rounded-xl p-5">
          <div className="flex items-center justify-between pb-3 border-b border-slate-800/80 mb-4">
            <h3 className="text-sm font-bold text-white flex items-center gap-2">
              <Layers className="w-4 h-4 text-cyan-400" />
              Interledger Packets Ledger ({packets.length})
            </h3>
            <span className="text-[11px] font-mono text-slate-400">Atomic Multi-Hop Audits</span>
          </div>

          <div className="overflow-x-auto">
            <table className="w-full text-left text-xs">
              <thead>
                <tr className="border-b border-slate-800 text-[11px] font-semibold text-slate-400">
                  <th className="pb-2">Packet ID</th>
                  <th className="pb-2">Route</th>
                  <th className="pb-2">Source Amount</th>
                  <th className="pb-2">Dest Amount</th>
                  <th className="pb-2">Fees</th>
                  <th className="pb-2 text-right">Status</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-800/60 font-mono text-[11px]">
                {packets.map(p => (
                  <tr 
                    key={p.packetId} 
                    onClick={() => setSelectedPacketId(p.packetId)}
                    className={`hover:bg-slate-900/60 cursor-pointer transition-colors ${
                      p.packetId === selectedPacket.packetId ? 'bg-slate-900/80' : ''
                    }`}
                  >
                    <td className="py-2.5 font-bold text-purple-300">
                      {p.packetId}
                    </td>
                    <td className="py-2.5 text-slate-300">
                      {p.sourceCurrency} → {p.destinationCurrency}
                    </td>
                    <td className="py-2.5 text-white font-bold">
                      ${parseFloat(p.totalSourceAmount).toLocaleString()}
                    </td>
                    <td className="py-2.5 text-emerald-400 font-bold">
                      {parseFloat(p.destinationAmount).toLocaleString()} {p.destinationCurrency}
                    </td>
                    <td className="py-2.5 text-slate-400">
                      ${parseFloat(p.totalConnectorFees).toLocaleString()}
                    </td>
                    <td className="py-2.5 text-right">
                      {getStatusBadge(p.status)}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </div>
      </div>
    </div>
  );
}
