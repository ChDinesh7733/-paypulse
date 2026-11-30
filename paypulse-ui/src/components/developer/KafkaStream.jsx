import React, { useState, useEffect } from 'react';
import { Database, Plus, Trash2, Pause, Play, Radio, Terminal } from 'lucide-react';
import { MOCK_KAFKA_EVENTS } from '../../api/mockData';

export default function KafkaStream() {
  const [events, setEvents] = useState(MOCK_KAFKA_EVENTS);
  const [isPaused, setIsPaused] = useState(false);

  // Periodic synthetic event generation if not paused
  useEffect(() => {
    if (isPaused) return;

    const interval = setInterval(() => {
      const types = ['PAYMENT_INITIATED', 'WALLET_DEBITED', 'WALLET_CREDITED', 'PAYMENT_COMPLETED'];
      const chosenType = types[Math.floor(Math.random() * types.length)];
      const randomPartition = Math.floor(Math.random() * 3);
      const randomAmount = '₹' + (Math.floor(5 + Math.random() * 95) * 1000).toLocaleString('en-IN');
      const timeStr = new Date().toLocaleTimeString([], { hour: '2-digit', minute: '2-digit', second: '2-digit', fractionalSecondDigits: 3 });

      const newEvt = {
        eventId: 'evt_' + Math.random().toString(36).substring(2, 10),
        eventType: chosenType,
        partition: randomPartition,
        offset: 14923 + Math.floor(Math.random() * 500),
        timestamp: timeStr,
        txId: 'tx_' + Math.random().toString(36).substring(2, 8),
        amount: randomAmount,
        status: chosenType === 'PAYMENT_COMPLETED' ? 'COMPLETED' : 'PROCESSING'
      };

      setEvents(prev => [newEvt, ...prev.slice(0, 19)]);
    }, 4500);

    return () => clearInterval(interval);
  }, [isPaused]);

  const emitManualEvent = () => {
    const timeStr = new Date().toLocaleTimeString([], { hour: '2-digit', minute: '2-digit', second: '2-digit', fractionalSecondDigits: 3 });
    const manualEvt = {
      eventId: 'evt_' + Math.random().toString(36).substring(2, 10),
      eventType: 'PAYMENT_INITIATED',
      partition: 0,
      offset: 15200 + events.length,
      timestamp: timeStr,
      txId: 'tx_manual_' + Math.random().toString(36).substring(2, 6),
      amount: '₹50,000',
      status: 'PENDING'
    };
    setEvents(prev => [manualEvt, ...prev]);
  };

  return (
    <div className="bg-slate-900/80 border border-slate-800/80 rounded-2xl p-5 backdrop-blur-sm space-y-4">
      {/* Header */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
        <div className="flex items-center space-x-2.5">
          <div className="p-2 bg-indigo-500/10 border border-indigo-500/20 text-indigo-400 rounded-xl">
            <Database className="w-4 h-4" />
          </div>
          <div>
            <h3 className="text-sm font-semibold text-white tracking-tight flex items-center space-x-2">
              <span>Apache Kafka Event Stream</span>
              <span className="flex items-center space-x-1 text-[10px] font-mono text-emerald-400 bg-emerald-500/10 px-2 py-0.5 rounded-full border border-emerald-500/20">
                <Radio className="w-3 h-3 animate-pulse" />
                <span>KRaft Broker :9092</span>
              </span>
            </h3>
            <p className="text-xs text-slate-400 font-mono mt-0.5">Topic: <code className="text-indigo-400">payment-events</code> (3 partitions, replication factor 1)</p>
          </div>
        </div>

        {/* Stream Actions */}
        <div className="flex items-center space-x-2">
          <button
            onClick={emitManualEvent}
            className="flex items-center space-x-1.5 px-3 py-1.5 bg-indigo-600/80 hover:bg-indigo-600 text-white rounded-lg text-xs font-medium transition-colors"
          >
            <Plus className="w-3.5 h-3.5" />
            <span>Emit Event</span>
          </button>

          <button
            onClick={() => setIsPaused(p => !p)}
            className="p-1.5 bg-slate-800 hover:bg-slate-700 text-slate-300 rounded-lg text-xs transition-colors"
            title={isPaused ? "Resume Stream" : "Pause Stream"}
          >
            {isPaused ? <Play className="w-3.5 h-3.5" /> : <Pause className="w-3.5 h-3.5" />}
          </button>

          <button
            onClick={() => setEvents([])}
            className="p-1.5 bg-slate-800 hover:bg-slate-700 text-slate-300 rounded-lg text-xs transition-colors"
            title="Clear Log"
          >
            <Trash2 className="w-3.5 h-3.5" />
          </button>
        </div>
      </div>

      {/* Terminal Display */}
      <div className="bg-slate-950 border border-slate-800 rounded-xl overflow-hidden font-mono text-xs">
        <div className="overflow-x-auto max-h-80">
          <table className="w-full text-left">
            <thead>
              <tr className="border-b border-slate-800 text-[10px] text-slate-400 uppercase tracking-wider bg-slate-900/60">
                <th className="py-2.5 px-3">Timestamp</th>
                <th className="py-2.5 px-3">Event ID</th>
                <th className="py-2.5 px-3">Event Type</th>
                <th className="py-2.5 px-3">Partition:Offset</th>
                <th className="py-2.5 px-3">Amount</th>
                <th className="py-2.5 px-3">Status</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-800/40 text-[11px]">
              {events.length === 0 ? (
                <tr>
                  <td colSpan={6} className="py-8 text-center text-slate-400">
                    No Kafka messages currently buffered.
                  </td>
                </tr>
              ) : (
                events.map((evt) => (
                  <tr key={evt.eventId} className="hover:bg-slate-900/60 transition-colors">
                    <td className="py-2 px-3 text-slate-400">{evt.timestamp}</td>
                    <td className="py-2 px-3 text-indigo-400">{evt.eventId}</td>
                    <td className="py-2 px-3">
                      <span className={`px-2 py-0.5 rounded text-[10px] font-bold ${
                        evt.eventType === 'PAYMENT_COMPLETED' ? 'bg-emerald-500/20 text-emerald-300' :
                        evt.eventType === 'PAYMENT_INITIATED' ? 'bg-indigo-500/20 text-indigo-300' :
                        'bg-amber-500/20 text-amber-300'
                      }`}>
                        {evt.eventType}
                      </span>
                    </td>
                    <td className="py-2 px-3 text-slate-400">
                      p{evt.partition} : #{evt.offset}
                    </td>
                    <td className="py-2 px-3 text-slate-200 font-semibold">{evt.amount}</td>
                    <td className="py-2 px-3">
                      <span className="text-[10px] text-emerald-400 font-mono">ACK</span>
                    </td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        </div>
      </div>
    </div>
  );
}
