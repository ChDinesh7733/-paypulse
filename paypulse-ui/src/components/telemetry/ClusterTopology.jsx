import React, { useState } from 'react';
import { Layers, Server, Activity, ArrowUpRight, CheckCircle2, RefreshCw, Zap, ShieldCheck, Code, ChevronDown, ChevronUp } from 'lucide-react';

const BASELINE_PODS = [
  { id: 'gw-1', name: 'api-gateway-74b8c-x1', service: 'API Gateway', status: 'Running', ready: '1/1', cpu: '160m', mem: '340Mi', node: 'ip-10-0-1-12', restarts: 0 },
  { id: 'gw-2', name: 'api-gateway-74b8c-x2', service: 'API Gateway', status: 'Running', ready: '1/1', cpu: '175m', mem: '350Mi', node: 'ip-10-0-2-41', restarts: 0 },
  { id: 'gw-3', name: 'api-gateway-74b8c-x3', service: 'API Gateway', status: 'Running', ready: '1/1', cpu: '150m', mem: '330Mi', node: 'ip-10-0-3-85', restarts: 0 },
  { id: 'wlt-1', name: 'wallet-service-89a1c-w1', service: 'Wallet Service', status: 'Running', ready: '1/1', cpu: '320m', mem: '480Mi', node: 'ip-10-0-1-12', restarts: 0 },
  { id: 'wlt-2', name: 'wallet-service-89a1c-w2', service: 'Wallet Service', status: 'Running', ready: '1/1', cpu: '340m', mem: '490Mi', node: 'ip-10-0-2-41', restarts: 0 },
  { id: 'wlt-3', name: 'wallet-service-89a1c-w3', service: 'Wallet Service', status: 'Running', ready: '1/1', cpu: '310m', mem: '470Mi', node: 'ip-10-0-3-85', restarts: 0 },
  { id: 'pay-1', name: 'payment-service-99b2d-p1', service: 'Payment Service', status: 'Running', ready: '1/1', cpu: '380m', mem: '520Mi', node: 'ip-10-0-1-12', restarts: 0 },
  { id: 'pay-2', name: 'payment-service-99b2d-p2', service: 'Payment Service', status: 'Running', ready: '1/1', cpu: '410m', mem: '530Mi', node: 'ip-10-0-2-41', restarts: 0 },
  { id: 'pay-3', name: 'payment-service-99b2d-p3', service: 'Payment Service', status: 'Running', ready: '1/1', cpu: '390m', mem: '515Mi', node: 'ip-10-0-3-85', restarts: 0 },
  { id: 'notif-1', name: 'notification-service-11c3e-n1', service: 'Notification Service', status: 'Running', ready: '1/1', cpu: '110m', mem: '280Mi', node: 'ip-10-0-1-12', restarts: 0 },
  { id: 'notif-2', name: 'notification-service-11c3e-n2', service: 'Notification Service', status: 'Running', ready: '1/1', cpu: '120m', mem: '290Mi', node: 'ip-10-0-2-41', restarts: 0 }
];

export default function ClusterTopology() {
  const [pods, setPods] = useState(BASELINE_PODS);
  const [isScaledOut, setIsScaledOut] = useState(false);
  const [isScaling, setIsScaling] = useState(false);
  const [showK8sYaml, setShowK8sYaml] = useState(false);
  const [clusterAlert, setClusterAlert] = useState(null);

  const handleTriggerHpaScaleOut = async () => {
    setIsScaling(true);
    setClusterAlert({
      type: 'warning',
      message: 'HPA Alert: CPU utilization exceeded 75% threshold. Provisioning +6 microservice worker pods across EKS zones...'
    });

    // Step 1: Provision pending pods
    const scaledPods = [
      ...BASELINE_PODS,
      { id: 'wlt-4', name: 'wallet-service-89a1c-w4', service: 'Wallet Service', status: 'ContainerCreating', ready: '0/1', cpu: '45m', mem: '120Mi', node: 'ip-10-0-1-12', restarts: 0 },
      { id: 'wlt-5', name: 'wallet-service-89a1c-w5', service: 'Wallet Service', status: 'ContainerCreating', ready: '0/1', cpu: '50m', mem: '125Mi', node: 'ip-10-0-3-85', restarts: 0 },
      { id: 'pay-4', name: 'payment-service-99b2d-p4', service: 'Payment Service', status: 'ContainerCreating', ready: '0/1', cpu: '60m', mem: '140Mi', node: 'ip-10-0-2-41', restarts: 0 },
      { id: 'pay-5', name: 'payment-service-99b2d-p5', service: 'Payment Service', status: 'ContainerCreating', ready: '0/1', cpu: '55m', mem: '135Mi', node: 'ip-10-0-1-12', restarts: 0 }
    ];
    setPods(scaledPods);

    await new Promise(r => setTimeout(r, 900));

    // Step 2: Pods transition to Running and 1/1 Ready
    setPods(scaledPods.map(p => ({
      ...p,
      status: 'Running',
      ready: '1/1',
      cpu: p.service === 'Wallet Service' ? '180m' : p.service === 'Payment Service' ? '195m' : p.cpu
    })));

    setClusterAlert({
      type: 'success',
      message: 'HPA Scale-Out Complete: Cluster stabilized at 15 total pods. CPU utilization rebalanced down to 34% per pod.'
    });

    setIsScaledOut(true);
    setIsScaling(false);
  };

  const handleScaleDown = async () => {
    setIsScaling(true);
    setClusterAlert({
      type: 'info',
      message: 'Traffic normalized. Initiating graceful pod scale-down with SIGTERM drainage (30s preStop hook)...'
    });

    await new Promise(r => setTimeout(r, 600));

    setPods(BASELINE_PODS);
    setClusterAlert({
      type: 'success',
      message: 'Cluster restored to baseline topology (11 pods across 3 multi-AZ availability zones).'
    });

    setIsScaledOut(false);
    setIsScaling(false);
  };

  return (
    <div className="bg-slate-900/80 border border-slate-800/80 rounded-2xl p-6 backdrop-blur-sm space-y-6">
      {/* Header */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div className="flex items-center space-x-3">
          <div className="p-2.5 bg-indigo-500/10 border border-indigo-500/20 text-indigo-400 rounded-xl">
            <Server className="w-5 h-5" />
          </div>
          <div>
            <div className="flex items-center space-x-2">
              <h3 className="text-base font-semibold text-white tracking-tight">
                Cloud-Native Kubernetes Cluster Topology & HPA
              </h3>
              <span className="text-[10px] font-mono bg-indigo-500/10 text-indigo-300 border border-indigo-500/20 px-2 py-0.5 rounded-full">
                AWS EKS • multi-AZ
              </span>
            </div>
            <p className="text-xs text-slate-400 mt-0.5">
              Live pod replication, rolling update status, and Horizontal Pod Autoscaling (HPA) telemetry
            </p>
          </div>
        </div>

        {/* Action Controls */}
        <div className="flex items-center space-x-3 text-xs font-mono">
          {!isScaledOut ? (
            <button
              onClick={handleTriggerHpaScaleOut}
              disabled={isScaling}
              className="flex items-center space-x-1.5 px-3.5 py-1.5 bg-gradient-to-r from-amber-600 to-amber-500 hover:from-amber-500 hover:to-amber-400 text-white rounded-xl transition-all shadow-md shadow-amber-500/20 disabled:opacity-50"
            >
              {isScaling ? <RefreshCw className="w-3.5 h-3.5 animate-spin" /> : <Zap className="w-3.5 h-3.5 fill-current" />}
              <span>Simulate Black Friday HPA Surge (+4 Pods)</span>
            </button>
          ) : (
            <button
              onClick={handleScaleDown}
              disabled={isScaling}
              className="flex items-center space-x-1.5 px-3.5 py-1.5 bg-slate-800 hover:bg-slate-700 text-slate-200 border border-slate-700 rounded-xl transition-all disabled:opacity-50"
            >
              {isScaling ? <RefreshCw className="w-3.5 h-3.5 animate-spin" /> : <ShieldCheck className="w-3.5 h-3.5 text-emerald-400" />}
              <span>Restore Baseline Topology (Scale Down)</span>
            </button>
          )}

          <button
            onClick={() => setShowK8sYaml(prev => !prev)}
            className="flex items-center space-x-1 px-3 py-1.5 bg-slate-950 hover:bg-slate-900 text-slate-300 border border-slate-800 rounded-xl transition-colors"
          >
            <Code className="w-3.5 h-3.5 text-indigo-400" />
            <span>K8s YAML</span>
            {showK8sYaml ? <ChevronUp className="w-3.5 h-3.5" /> : <ChevronDown className="w-3.5 h-3.5" />}
          </button>
        </div>
      </div>

      {/* Alert Banner */}
      {clusterAlert && (
        <div className={`p-3.5 rounded-xl border text-xs flex items-center justify-between animate-fade-in font-mono ${
          clusterAlert.type === 'warning'
            ? 'bg-amber-500/10 border-amber-500/30 text-amber-300'
            : clusterAlert.type === 'success'
            ? 'bg-emerald-500/10 border-emerald-500/30 text-emerald-300'
            : 'bg-indigo-500/10 border-indigo-500/30 text-indigo-300'
        }`}>
          <div className="flex items-center space-x-2">
            <CheckCircle2 className="w-4 h-4 flex-shrink-0" />
            <span>{clusterAlert.message}</span>
          </div>
          <span className="text-[10px] bg-slate-950 px-2 py-0.5 rounded border border-slate-800">
            {pods.length} Active Pods
          </span>
        </div>
      )}

      {/* K8s YAML Drawer */}
      {showK8sYaml && (
        <div className="bg-slate-950 p-4 rounded-xl border border-slate-800 space-y-2 animate-fade-in font-mono text-xs">
          <div className="flex items-center justify-between text-slate-400 border-b border-slate-800/80 pb-2">
            <span className="text-indigo-400 font-semibold">k8s/hpa.yaml • Kubernetes Autoscaling Definition</span>
            <span className="text-[10px] text-emerald-400 bg-emerald-500/10 px-2 py-0.5 rounded border border-emerald-500/20">
              autoscaling/v2
            </span>
          </div>
          <pre className="text-slate-300 text-[11px] overflow-x-auto p-2 bg-slate-900/60 rounded-lg max-h-48">
{`apiVersion: autoscaling/v2
kind: HorizontalPodAutoscaler
metadata:
  name: wallet-service-hpa
  namespace: paypulse-production
spec:
  scaleTargetRef:
    apiVersion: apps/v1
    kind: Deployment
    name: wallet-service
  minReplicas: 3
  maxReplicas: 20
  metrics:
    - type: Resource
      resource:
        name: cpu
        target:
          type: Utilization
          averageUtilization: 75`}
          </pre>
        </div>
      )}

      {/* Cluster Stats Strip */}
      <div className="grid grid-cols-2 sm:grid-cols-4 gap-3 text-xs font-mono">
        <div className="bg-slate-950/80 border border-slate-800/80 p-3 rounded-xl">
          <span className="text-slate-400 text-[10px] uppercase">Cluster Namespace</span>
          <div className="text-sm font-bold text-white mt-0.5">paypulse-production</div>
          <div className="text-[10px] text-emerald-400 mt-0.5">✓ Istio Service Mesh Active</div>
        </div>

        <div className="bg-slate-950/80 border border-slate-800/80 p-3 rounded-xl">
          <span className="text-slate-400 text-[10px] uppercase">Total Healthy Pods</span>
          <div className="text-sm font-bold text-emerald-400 mt-0.5">{pods.length} Replicas</div>
          <div className="text-[10px] text-slate-400 mt-0.5">0 Failed • 0 CrashLoopBackOff</div>
        </div>

        <div className="bg-slate-950/80 border border-slate-800/80 p-3 rounded-xl">
          <span className="text-slate-400 text-[10px] uppercase">Node Distribution</span>
          <div className="text-sm font-bold text-indigo-300 mt-0.5">3 Availability Zones</div>
          <div className="text-[10px] text-slate-400 mt-0.5">us-east-1a, 1b, 1c</div>
        </div>

        <div className="bg-slate-950/80 border border-slate-800/80 p-3 rounded-xl">
          <span className="text-slate-400 text-[10px] uppercase">Rolling Update Strategy</span>
          <div className="text-sm font-bold text-white mt-0.5">Zero Downtime</div>
          <div className="text-[10px] text-slate-400 mt-0.5">maxSurge: 25%, maxUnavail: 0</div>
        </div>
      </div>

      {/* Pods Table Grid */}
      <div className="overflow-x-auto rounded-xl border border-slate-800/80 bg-slate-950/60">
        <table className="w-full text-left border-collapse text-xs font-mono">
          <thead>
            <tr className="border-b border-slate-800 text-slate-400 bg-slate-950/90 uppercase text-[10px]">
              <th className="py-2.5 px-4">Pod Name</th>
              <th className="py-2.5 px-4">Microservice Tier</th>
              <th className="py-2.5 px-4">Status</th>
              <th className="py-2.5 px-4">Ready</th>
              <th className="py-2.5 px-4">CPU Usage</th>
              <th className="py-2.5 px-4">Memory</th>
              <th className="py-2.5 px-4">Worker Node</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-slate-800/60 text-slate-300">
            {pods.map((p) => {
              const isCreating = p.status === 'ContainerCreating';
              return (
                <tr key={p.id} className="hover:bg-slate-900/50 transition-colors">
                  <td className="py-2.5 px-4 text-indigo-300 font-semibold flex items-center space-x-2">
                    <span className={`w-2 h-2 rounded-full ${isCreating ? 'bg-amber-400 animate-ping' : 'bg-emerald-400'}`} />
                    <span>{p.name}</span>
                  </td>
                  <td className="py-2.5 px-4 text-slate-300">{p.service}</td>
                  <td className="py-2.5 px-4">
                    <span className={`px-2 py-0.5 rounded text-[10px] font-bold border ${
                      isCreating
                        ? 'bg-amber-500/10 text-amber-400 border-amber-500/20'
                        : 'bg-emerald-500/10 text-emerald-400 border-emerald-500/20'
                    }`}>
                      {p.status}
                    </span>
                  </td>
                  <td className="py-2.5 px-4 text-slate-400">{p.ready}</td>
                  <td className="py-2.5 px-4 font-bold text-white">{p.cpu}</td>
                  <td className="py-2.5 px-4 text-slate-400">{p.mem}</td>
                  <td className="py-2.5 px-4 text-slate-500 text-[11px]">{p.node}</td>
                </tr>
              );
            })}
          </tbody>
        </table>
      </div>
    </div>
  );
}
