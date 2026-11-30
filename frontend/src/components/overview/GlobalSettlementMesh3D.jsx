import React, { useRef, useEffect, useState, useCallback } from 'react';
import { Globe, Layers, Eye, Zap, Shield, RefreshCw, Cpu, Activity, Compass, Play, Pause } from 'lucide-react';

// Global Financial Hubs with 3D Spherical Coordinates
const GLOBAL_HUBS = [
  { id: 'mumbai', name: 'Mumbai HQ (BBY-01)', lat: 19.0760, lon: 72.8777, rail: 'Primary Outbox Event Sourced', color: '#10b981', tps: '4,280' },
  { id: 'singapore', name: 'Singapore (SG-02)', lat: 1.3521, lon: 103.8198, rail: 'CRDT Anti-Entropy Replica', color: '#06b6d4', tps: '3,150' },
  { id: 'london', name: 'London (LND-03)', lat: 51.5074, lon: -0.1278, rail: 'ISO 20022 Clearing (pacs.008)', color: '#8b5cf6', tps: '2,420' },
  { id: 'frankfurt', name: 'Frankfurt (FRA-04)', lat: 50.1109, lon: 8.6821, rail: 'TARGET2 / SEPA PVP Rail', color: '#3b82f6', tps: '1,890' },
  { id: 'newyork', name: 'New York (NYC-05)', lat: 40.7128, lon: -74.0060, rail: 'FedNow / Fedwire STIP Engine', color: '#f59e0b', tps: '3,850' },
  { id: 'tokyo', name: 'Tokyo (TYO-06)', lat: 35.6762, lon: 139.6503, rail: 'Z3 SMT Invariant Verifier', color: '#ec4899', tps: '1,640' },
  { id: 'zurich', name: 'Zurich (ZUR-07)', lat: 47.3769, lon: 8.5417, rail: 'Post-Quantum ML-DSA-65 Vault', color: '#a855f7', tps: '980' }
];

// Active Corridors between Hubs
const CORRIDORS = [
  { from: 0, to: 1, name: 'Mumbai ↔ Singapore (CRDT)', color: '#06b6d4' },
  { from: 0, to: 2, name: 'Mumbai ↔ London (ISO 20022)', color: '#8b5cf6' },
  { from: 1, to: 5, name: 'Singapore ↔ Tokyo (Arbitrage)', color: '#ec4899' },
  { from: 2, to: 3, name: 'London ↔ Frankfurt (PVP)', color: '#3b82f6' },
  { from: 2, to: 4, name: 'London ↔ New York (Cross-Atlantic)', color: '#f59e0b' },
  { from: 4, to: 0, name: 'New York ↔ Mumbai (Direct Nostro)', color: '#10b981' },
  { from: 3, to: 6, name: 'Frankfurt ↔ Zurich (PQC Guard)', color: '#a855f7' }
];

export default function GlobalSettlementMesh3D() {
  const canvasRef = useRef(null);
  const [activeMode, setActiveMode] = useState('globe'); // 'globe', 'lattice', 'quantum'
  const [isRotating, setIsRotating] = useState(true);
  const [selectedHub, setSelectedHub] = useState(GLOBAL_HUBS[0]);
  const [cameraSpeed, setCameraSpeed] = useState(0.007);
  const [fps, setFps] = useState(60);

  // 3D Camera & Rotation state
  const rotRef = useRef({ x: 0.25, y: 0.0, targetX: 0.25, targetY: 0.0 });
  const isDraggingRef = useRef(false);
  const dragStartRef = useRef({ x: 0, y: 0 });
  const animFrameRef = useRef(null);
  const lastTimeRef = useRef(performance.now());
  const fpsCountRef = useRef({ frames: 0, lastCheck: performance.now() });

  // Convert Lat/Lon to 3D Cartesian coordinates on sphere
  const latLonToSphere = (lat, lon, radius) => {
    const phi = (90 - lat) * (Math.PI / 180);
    const theta = (lon + 180) * (Math.PI / 180);
    return {
      x: -radius * Math.sin(phi) * Math.cos(theta),
      y: radius * Math.cos(phi),
      z: radius * Math.sin(phi) * Math.sin(theta)
    };
  };

  // 3D Rotation Matrix application
  const rotate3D = (point, rotX, rotY) => {
    // Rotate around Y axis
    const cosY = Math.cos(rotY);
    const sinY = Math.sin(rotY);
    const x1 = point.x * cosY + point.z * sinY;
    const z1 = -point.x * sinY + point.z * cosY;

    // Rotate around X axis
    const cosX = Math.cos(rotX);
    const sinX = Math.sin(rotX);
    const y2 = point.y * cosX - z1 * sinX;
    const z2 = point.y * sinX + z1 * cosX;

    return { x: x1, y: y2, z: z2 };
  };

  // Perspective 3D Projection to 2D Screen
  const project3D = (point, width, height, fov = 420, camDist = 380) => {
    const distance = camDist + point.z;
    const scale = distance > 0 ? fov / distance : 0;
    return {
      x: width / 2 + point.x * scale,
      y: height / 2 + point.y * scale,
      scale: scale,
      depth: point.z,
      visible: point.z < 280
    };
  };

  useEffect(() => {
    const canvas = canvasRef.current;
    if (!canvas) return;
    const ctx = canvas.getContext('2d');

    // Generate static 3D stars background
    const stars = [];
    for (let i = 0; i < 90; i++) {
      const u = Math.random();
      const v = Math.random();
      const theta = u * 2.0 * Math.PI;
      const phi = Math.acos(2.0 * v - 1.0);
      const r = 240 + Math.random() * 80;
      stars.push({
        x: r * Math.sin(phi) * Math.cos(theta),
        y: r * Math.sin(phi) * Math.sin(theta),
        z: r * Math.cos(phi),
        brightness: 0.3 + Math.random() * 0.7,
        size: 0.8 + Math.random() * 1.5
      });
    }

    // Geodesic Wireframe Rings for Sphere
    const sphereRings = [];
    const sphereRadius = 140;
    for (let lat = -60; lat <= 60; lat += 30) {
      const points = [];
      for (let lon = 0; lon <= 360; lon += 15) {
        points.push(latLonToSphere(lat, lon, sphereRadius));
      }
      sphereRings.push(points);
    }
    for (let lon = 0; lon < 360; lon += 45) {
      const points = [];
      for (let lat = -80; lat <= 80; lat += 10) {
        points.push(latLonToSphere(lat, lon, sphereRadius));
      }
      sphereRings.push(points);
    }

    // Merkle Octahedron 3D Vertices (for 'lattice' mode)
    const latticeVertices = [
      { x: 0, y: -160, z: 0 },
      { x: 140, y: 0, z: 0 },
      { x: 0, y: 0, z: 140 },
      { x: -140, y: 0, z: 0 },
      { x: 0, y: 0, z: -140 },
      { x: 0, y: 160, z: 0 }
    ];
    const latticeEdges = [
      [0, 1], [0, 2], [0, 3], [0, 4],
      [5, 1], [5, 2], [5, 3], [5, 4],
      [1, 2], [2, 3], [3, 4], [4, 1]
    ];

    // Photonic Settlement Packet Particles flowing on corridors
    const packets = CORRIDORS.map((c, idx) => ({
      corridorIdx: idx,
      progress: (idx * 0.18) % 1.0,
      speed: 0.006 + (idx % 3) * 0.002,
      color: c.color
    }));

    let animId;
    let t = 0;

    const render = (currentTime) => {
      // Calculate real FPS
      fpsCountRef.current.frames++;
      if (currentTime - fpsCountRef.current.lastCheck > 800) {
        const measured = Math.round((fpsCountRef.current.frames * 1000) / (currentTime - fpsCountRef.current.lastCheck));
        setFps(Math.min(60, measured));
        fpsCountRef.current.frames = 0;
        fpsCountRef.current.lastCheck = currentTime;
      }

      t += 0.015;
      const width = canvas.width;
      const height = canvas.height;

      // Handle Smooth Camera Rotation
      if (isRotating && !isDraggingRef.current) {
        rotRef.current.y += cameraSpeed;
      }

      const rotX = rotRef.current.x;
      const rotY = rotRef.current.y;

      // Clear Canvas with subtle dark glow
      ctx.clearRect(0, 0, width, height);

      // Radial Dark Space Backdrop
      const bgGrad = ctx.createRadialGradient(width / 2, height / 2, 20, width / 2, height / 2, width / 2);
      bgGrad.addColorStop(0, 'rgba(15, 23, 42, 0.4)');
      bgGrad.addColorStop(0.7, 'rgba(2, 6, 23, 0.7)');
      bgGrad.addColorStop(1, 'rgba(2, 6, 23, 0.95)');
      ctx.fillStyle = bgGrad;
      ctx.fillRect(0, 0, width, height);

      // 1. Draw 3D Depth Starfield
      stars.forEach(s => {
        const rotated = rotate3D(s, rotX * 0.3, rotY * 0.3);
        const p = project3D(rotated, width, height, 480, 420);
        if (p.visible) {
          const alpha = Math.max(0.1, (p.depth + 300) / 600) * s.brightness;
          ctx.beginPath();
          ctx.arc(p.x, p.y, s.size * p.scale, 0, Math.PI * 2);
          ctx.fillStyle = `rgba(165, 180, 252, ${alpha})`;
          ctx.fill();
        }
      });

      // 2. Render Based on Selected 3D Mode
      if (activeMode === 'globe') {
        // Draw 3D Geodesic Sphere Wireframe
        sphereRings.forEach(ring => {
          ctx.beginPath();
          let started = false;
          ring.forEach(pt => {
            const rot = rotate3D(pt, rotX, rotY);
            const p = project3D(rot, width, height);
            if (p.visible) {
              if (!started) {
                ctx.moveTo(p.x, p.y);
                started = true;
              } else {
                ctx.lineTo(p.x, p.y);
              }
            }
          });
          ctx.strokeStyle = 'rgba(99, 102, 241, 0.08)';
          ctx.lineWidth = 1;
          ctx.stroke();
        });

        // Atmosphere Glow around Sphere
        const centerProjected = project3D({ x: 0, y: 0, z: 0 }, width, height);
        const atmoGrad = ctx.createRadialGradient(
          centerProjected.x, centerProjected.y, sphereRadius * 0.7 * centerProjected.scale,
          centerProjected.x, centerProjected.y, sphereRadius * 1.25 * centerProjected.scale
        );
        atmoGrad.addColorStop(0, 'rgba(99, 102, 241, 0.05)');
        atmoGrad.addColorStop(0.8, 'rgba(6, 182, 212, 0.08)');
        atmoGrad.addColorStop(1, 'rgba(2, 6, 23, 0)');
        ctx.fillStyle = atmoGrad;
        ctx.beginPath();
        ctx.arc(centerProjected.x, centerProjected.y, sphereRadius * 1.25 * centerProjected.scale, 0, Math.PI * 2);
        ctx.fill();

        // Draw 3D Geodesic Corridors (Curved Flight Arcs)
        CORRIDORS.forEach(corridor => {
          const h1 = GLOBAL_HUBS[corridor.from];
          const h2 = GLOBAL_HUBS[corridor.to];
          const p1 = latLonToSphere(h1.lat, h1.lon, sphereRadius);
          const p2 = latLonToSphere(h2.lat, h2.lon, sphereRadius);

          // Elevated Arc Apex
          const midX = (p1.x + p2.x) / 2;
          const midY = (p1.y + p2.y) / 2;
          const midZ = (p1.z + p2.z) / 2;
          const midLen = Math.sqrt(midX * midX + midY * midY + midZ * midZ) || 1;
          const arcElevation = sphereRadius * 1.35;
          const apex = {
            x: (midX / midLen) * arcElevation,
            y: (midY / midLen) * arcElevation,
            z: (midZ / midLen) * arcElevation
          };

          // Project Arc Points
          const steps = 18;
          ctx.beginPath();
          let started = false;
          let avgZ = 0;

          for (let i = 0; i <= steps; i++) {
            const ratio = i / steps;
            // Quadratic Bezier interpolation in 3D
            const ix = (1 - ratio) * (1 - ratio) * p1.x + 2 * (1 - ratio) * ratio * apex.x + ratio * ratio * p2.x;
            const iy = (1 - ratio) * (1 - ratio) * p1.y + 2 * (1 - ratio) * ratio * apex.y + ratio * ratio * p2.y;
            const iz = (1 - ratio) * (1 - ratio) * p1.z + 2 * (1 - ratio) * ratio * apex.z + ratio * ratio * p2.z;

            const rot = rotate3D({ x: ix, y: iy, z: iz }, rotX, rotY);
            const proj = project3D(rot, width, height);
            avgZ += rot.z;

            if (proj.visible) {
              if (!started) {
                ctx.moveTo(proj.x, proj.y);
                started = true;
              } else {
                ctx.lineTo(proj.x, proj.y);
              }
            }
          }

          avgZ /= steps;
          const depthAlpha = Math.max(0.12, (avgZ + 180) / 360);
          ctx.strokeStyle = corridor.color;
          ctx.globalAlpha = depthAlpha * 0.7;
          ctx.lineWidth = 1.8;
          ctx.setLineDash([4, 4]);
          ctx.stroke();
          ctx.setLineDash([]);
          ctx.globalAlpha = 1.0;
        });

        // 3. Draw Photonic Settlement Packets Traveling on Corridors
        packets.forEach(packet => {
          packet.progress = (packet.progress + packet.speed) % 1.0;
          const corridor = CORRIDORS[packet.corridorIdx];
          const h1 = GLOBAL_HUBS[corridor.from];
          const h2 = GLOBAL_HUBS[corridor.to];
          const p1 = latLonToSphere(h1.lat, h1.lon, sphereRadius);
          const p2 = latLonToSphere(h2.lat, h2.lon, sphereRadius);

          const midX = (p1.x + p2.x) / 2;
          const midY = (p1.y + p2.y) / 2;
          const midZ = (p1.z + p2.z) / 2;
          const midLen = Math.sqrt(midX * midX + midY * midY + midZ * midZ) || 1;
          const arcElevation = sphereRadius * 1.35;
          const apex = {
            x: (midX / midLen) * arcElevation,
            y: (midY / midLen) * arcElevation,
            z: (midZ / midLen) * arcElevation
          };

          const ratio = packet.progress;
          const px = (1 - ratio) * (1 - ratio) * p1.x + 2 * (1 - ratio) * ratio * apex.x + ratio * ratio * p2.x;
          const py = (1 - ratio) * (1 - ratio) * p1.y + 2 * (1 - ratio) * ratio * apex.y + ratio * ratio * p2.y;
          const pz = (1 - ratio) * (1 - ratio) * p1.z + 2 * (1 - ratio) * ratio * apex.z + ratio * ratio * p2.z;

          const rot = rotate3D({ x: px, y: py, z: pz }, rotX, rotY);
          const proj = project3D(rot, width, height);

          if (proj.visible) {
            // Glowing Photonic Head
            ctx.beginPath();
            ctx.arc(proj.x, proj.y, 3.8 * proj.scale, 0, Math.PI * 2);
            ctx.fillStyle = packet.color;
            ctx.shadowColor = packet.color;
            ctx.shadowBlur = 12;
            ctx.fill();
            ctx.shadowBlur = 0;
          }
        });

        // 4. Draw Global Hub Nodes with 3D Depth Sorting
        const projectedHubs = GLOBAL_HUBS.map(hub => {
          const pt = latLonToSphere(hub.lat, hub.lon, sphereRadius);
          const rot = rotate3D(pt, rotX, rotY);
          const proj = project3D(rot, width, height);
          return { hub, rot, proj };
        });

        // Sort by depth (back-to-front rendering)
        projectedHubs.sort((a, b) => b.rot.z - a.rot.z);

        projectedHubs.forEach(({ hub, rot, proj }) => {
          if (!proj.visible) return;

          const isFront = rot.z > -40;
          const isSelected = selectedHub.id === hub.id;
          const baseAlpha = isFront ? 1.0 : 0.35;
          const nodeRadius = (isSelected ? 7.5 : 5.0) * proj.scale;

          // Pulsing Beacon Waves
          if (isFront) {
            const pulseR = nodeRadius + (Math.sin(t * 3 + hub.lat) + 1) * 6;
            ctx.beginPath();
            ctx.arc(proj.x, proj.y, pulseR, 0, Math.PI * 2);
            ctx.strokeStyle = hub.color;
            ctx.globalAlpha = 0.3;
            ctx.lineWidth = 1.2;
            ctx.stroke();
            ctx.globalAlpha = 1.0;
          }

          // Node Solid Core
          ctx.beginPath();
          ctx.arc(proj.x, proj.y, nodeRadius, 0, Math.PI * 2);
          ctx.fillStyle = hub.color;
          ctx.shadowColor = hub.color;
          ctx.shadowBlur = isFront ? 15 : 4;
          ctx.globalAlpha = baseAlpha;
          ctx.fill();
          ctx.shadowBlur = 0;

          // Inner Specular White Core
          ctx.beginPath();
          ctx.arc(proj.x, proj.y, nodeRadius * 0.45, 0, Math.PI * 2);
          ctx.fillStyle = '#ffffff';
          ctx.fill();
          ctx.globalAlpha = 1.0;

          // Foreground Node Text Callout
          if (isFront) {
            ctx.font = 'bold 11px JetBrains Mono, monospace';
            ctx.fillStyle = '#ffffff';
            ctx.fillText(hub.name.split(' ')[0], proj.x + nodeRadius + 6, proj.y - 2);

            ctx.font = '9px JetBrains Mono, monospace';
            ctx.fillStyle = hub.color;
            ctx.fillText(`${hub.tps} TPS`, proj.x + nodeRadius + 6, proj.y + 10);
          }
        });

      } else if (activeMode === 'lattice') {
        // 3D Merkle Octahedron Lattice Visualizer
        const rotatedVertices = latticeVertices.map(v => rotate3D(v, rotX, rotY));
        const projectedVertices = rotatedVertices.map(v => project3D(v, width, height, 450, 360));

        // Draw Edges
        latticeEdges.forEach(([i, j]) => {
          const p1 = projectedVertices[i];
          const p2 = projectedVertices[j];
          if (p1.visible && p2.visible) {
            const avgZ = (rotatedVertices[i].z + rotatedVertices[j].z) / 2;
            const alpha = Math.max(0.2, (avgZ + 180) / 360);
            ctx.beginPath();
            ctx.moveTo(p1.x, p1.y);
            ctx.lineTo(p2.x, p2.y);
            ctx.strokeStyle = `rgba(168, 85, 247, ${alpha})`;
            ctx.lineWidth = 2.2;
            ctx.shadowColor = '#c084fc';
            ctx.shadowBlur = 8;
            ctx.stroke();
            ctx.shadowBlur = 0;
          }
        });

        // Draw Merkle Node Spheres
        projectedVertices.forEach((p, idx) => {
          if (!p.visible) return;
          ctx.beginPath();
          ctx.arc(p.x, p.y, 8 * p.scale, 0, Math.PI * 2);
          ctx.fillStyle = idx === 0 ? '#10b981' : idx === 5 ? '#f59e0b' : '#06b6d4';
          ctx.shadowColor = ctx.fillStyle;
          ctx.shadowBlur = 16;
          ctx.fill();
          ctx.shadowBlur = 0;

          // Hash Coordinate Tag
          ctx.font = '10px JetBrains Mono, monospace';
          ctx.fillStyle = '#e2e8f0';
          ctx.fillText(`π_${idx} = 0x${(idx * 7391 + 42).toString(16)}`, p.x + 12, p.y + 4);
        });

      } else if (activeMode === 'quantum') {
        // 3D Quantum Flux Torus Field
        const rings = 12;
        const ringSegments = 20;
        const R = 110;
        const r = 40;

        for (let i = 0; i < rings; i++) {
          const u = (i / rings) * Math.PI * 2 + t * 0.4;
          ctx.beginPath();
          let started = false;

          for (let j = 0; j <= ringSegments; j++) {
            const v = (j / ringSegments) * Math.PI * 2;
            const x = (R + r * Math.cos(v)) * Math.cos(u);
            const y = (R + r * Math.cos(v)) * Math.sin(u);
            const z = r * Math.sin(v);

            const rot = rotate3D({ x, y, z }, rotX, rotY);
            const p = project3D(rot, width, height, 440, 380);

            if (p.visible) {
              if (!started) {
                ctx.moveTo(p.x, p.y);
                started = true;
              } else {
                ctx.lineTo(p.x, p.y);
              }
            }
          }
          ctx.strokeStyle = `hsl(${(i * 30 + t * 40) % 360}, 85%, 65%)`;
          ctx.lineWidth = 1.4;
          ctx.globalAlpha = 0.55;
          ctx.stroke();
          ctx.globalAlpha = 1.0;
        }
      }

      animId = requestAnimationFrame(render);
    };

    animId = requestAnimationFrame(render);
    return () => cancelAnimationFrame(animId);
  }, [activeMode, isRotating, cameraSpeed, selectedHub]);

  // Mouse Interaction Handlers for 360 Orbital Control
  const handleMouseDown = (e) => {
    isDraggingRef.current = true;
    dragStartRef.current = { x: e.clientX, y: e.clientY };
  };

  const handleMouseMove = (e) => {
    if (!isDraggingRef.current) return;
    const deltaX = e.clientX - dragStartRef.current.x;
    const deltaY = e.clientY - dragStartRef.current.y;

    rotRef.current.y += deltaX * 0.007;
    rotRef.current.x = Math.max(-1.2, Math.min(1.2, rotRef.current.x + deltaY * 0.007));

    dragStartRef.current = { x: e.clientX, y: e.clientY };
  };

  const handleMouseUp = () => {
    isDraggingRef.current = false;
  };

  return (
    <div className="bg-gradient-to-br from-slate-900/95 via-indigo-950/30 to-slate-950 border border-indigo-500/30 rounded-3xl p-5 sm:p-6 shadow-2xl backdrop-blur-xl relative overflow-hidden space-y-4">
      {/* Top Header & Interactive Mode Selectors */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3 pb-3 border-b border-slate-800">
        <div>
          <div className="flex items-center space-x-2">
            <span className="flex h-2 w-2 rounded-full bg-cyan-400 animate-ping" />
            <span className="px-2.5 py-0.5 rounded-full text-[10px] font-mono font-bold bg-cyan-500/10 text-cyan-300 border border-cyan-500/30 uppercase tracking-widest flex items-center space-x-1">
              <Compass className="w-3 h-3 text-cyan-400 animate-spin" />
              <span>3D Real-Time Spatial Engine</span>
            </span>
            <span className="px-2 py-0.5 rounded-full text-[10px] font-mono bg-emerald-500/10 text-emerald-400 border border-emerald-500/20">
              60 FPS Native WebGL / Canvas
            </span>
          </div>

          <h3 className="text-lg sm:text-xl font-bold text-white tracking-tight mt-1.5 flex items-center space-x-2">
            <span>Global Settlement Mesh &amp; 3D Photonic Corridor Hologram</span>
          </h3>
          <p className="text-xs text-slate-400">
            Real-time orbital projection of cross-border payment corridors, CRDT anti-entropy replicas, and Z3 mathematical verification nodes.
          </p>
        </div>

        {/* View Mode Switcher Pills */}
        <div className="flex items-center space-x-1.5 bg-slate-950/80 p-1 rounded-xl border border-slate-800">
          {[
            { id: 'globe', label: '3D Settlement Mesh', icon: Globe },
            { id: 'lattice', label: 'Merkle Octahedron', icon: Layers },
            { id: 'quantum', label: 'Quantum Torus Flux', icon: Zap }
          ].map((mode) => {
            const Icon = mode.icon;
            const isActive = activeMode === mode.id;
            return (
              <button
                key={mode.id}
                onClick={() => setActiveMode(mode.id)}
                className={`flex items-center space-x-1.5 px-3 py-1.5 rounded-lg text-xs font-mono font-medium transition-all ${
                  isActive
                    ? 'bg-indigo-600 text-white shadow-md shadow-indigo-600/30'
                    : 'text-slate-400 hover:text-white hover:bg-slate-900'
                }`}
              >
                <Icon className="w-3.5 h-3.5" />
                <span className="hidden md:inline">{mode.label}</span>
              </button>
            );
          })}
        </div>
      </div>

      {/* Main 3D Canvas Viewport */}
      <div 
        className="relative w-full h-[440px] sm:h-[480px] bg-slate-950 rounded-2xl border border-slate-800/80 overflow-hidden cursor-grab active:cursor-grabbing select-none"
        onMouseDown={handleMouseDown}
        onMouseMove={handleMouseMove}
        onMouseUp={handleMouseUp}
        onMouseLeave={handleMouseUp}
      >
        <canvas
          ref={canvasRef}
          width={1200}
          height={600}
          className="w-full h-full object-cover"
        />

        {/* Floating Real-Time HUD Overlay (Top-Left) */}
        <div className="absolute top-3 left-3 bg-slate-900/80 border border-slate-700/60 rounded-xl p-3 backdrop-blur-md text-[11px] font-mono space-y-1.5 pointer-events-none shadow-lg">
          <div className="flex items-center justify-between space-x-4">
            <span className="text-slate-400">Rendering Engine:</span>
            <span className="text-emerald-400 font-bold">Hardware Canvas 3D</span>
          </div>
          <div className="flex items-center justify-between space-x-4">
            <span className="text-slate-400">Frame Stability:</span>
            <span className="text-cyan-400 font-bold">{fps} FPS (Smooth)</span>
          </div>
          <div className="flex items-center justify-between space-x-4">
            <span className="text-slate-400">Global Hubs Online:</span>
            <span className="text-indigo-300 font-bold">7 Corridors Active</span>
          </div>
          <div className="flex items-center justify-between space-x-4">
            <span className="text-slate-400">Mesh Cryptography:</span>
            <span className="text-purple-300 font-bold">NIST ML-DSA-65</span>
          </div>
        </div>

        {/* Floating Quick Camera Controls (Bottom-Right) */}
        <div className="absolute bottom-3 right-3 flex items-center space-x-2 bg-slate-900/85 border border-slate-700/60 rounded-xl px-3 py-1.5 backdrop-blur-md text-xs font-mono">
          <button
            onClick={() => setIsRotating(!isRotating)}
            className="flex items-center space-x-1.5 text-slate-300 hover:text-white transition-colors"
            title="Toggle Auto-Orbit"
          >
            {isRotating ? <Pause className="w-3.5 h-3.5 text-amber-400" /> : <Play className="w-3.5 h-3.5 text-emerald-400" />}
            <span>{isRotating ? 'Pause Orbit' : 'Auto Orbit'}</span>
          </button>
          <span className="text-slate-700">|</span>
          <button
            onClick={() => {
              rotRef.current = { x: 0.25, y: 0.0, targetX: 0.25, targetY: 0.0 };
            }}
            className="flex items-center space-x-1 text-slate-400 hover:text-white transition-colors"
            title="Reset Camera View to Origin"
          >
            <RefreshCw className="w-3 h-3 text-indigo-400" />
            <span>Reset</span>
          </button>
        </div>

        {/* Drag Instruction Banner */}
        <div className="absolute bottom-3 left-3 text-[10px] font-mono text-slate-500 pointer-events-none hidden sm:block">
          Click &amp; Drag anywhere to orbit 360° in 3D space
        </div>
      </div>

      {/* Global Corridor Hub Pills Selector */}
      <div className="grid grid-cols-2 sm:grid-cols-4 lg:grid-cols-7 gap-2">
        {GLOBAL_HUBS.map(hub => {
          const isSelected = selectedHub.id === hub.id;
          return (
            <button
              key={hub.id}
              onClick={() => setSelectedHub(hub)}
              className={`p-2.5 rounded-xl border text-left transition-all ${
                isSelected
                  ? 'bg-indigo-600/20 border-indigo-500/60 shadow-lg shadow-indigo-500/10'
                  : 'bg-slate-950/60 border-slate-800/80 hover:bg-slate-900/80 hover:border-slate-700'
              }`}
            >
              <div className="flex items-center space-x-1.5 mb-1">
                <span className="w-2 h-2 rounded-full" style={{ backgroundColor: hub.color }} />
                <span className="text-[11px] font-bold text-white truncate font-mono">{hub.name.split(' ')[0]}</span>
              </div>
              <div className="text-[10px] font-mono text-slate-400 truncate">{hub.rail}</div>
              <div className="text-[10px] font-mono font-bold mt-1 text-emerald-400">{hub.tps} TPS</div>
            </button>
          );
        })}
      </div>
    </div>
  );
}
