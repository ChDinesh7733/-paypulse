import React, { useRef, useEffect, useState } from 'react';
import { Shield, Lock, Cpu, Key, Activity, Sparkles } from 'lucide-react';

export default function AuthEnclaveHologram3D() {
  const canvasRef = useRef(null);
  const [isHovered, setIsHovered] = useState(false);
  const mouseRef = useRef({ x: 0, y: 0 });

  useEffect(() => {
    const canvas = canvasRef.current;
    if (!canvas) return;
    const ctx = canvas.getContext('2d');

    let animId;
    const width = (canvas.width = 320);
    const height = (canvas.height = 140);

    const fov = 260;
    const project = (x, y, z) => {
      const distance = 300 + z;
      const scale = distance > 0 ? fov / distance : 0;
      return {
        x: width / 2 + x * scale,
        y: height / 2 + y * scale,
        scale,
        depth: z,
        visible: distance > 10
      };
    };

    const rotate = (x, y, z, ax, ay) => {
      const cosY = Math.cos(ay);
      const sinY = Math.sin(ay);
      const x1 = x * cosY + z * sinY;
      const z1 = -x * sinY + z * cosY;

      const cosX = Math.cos(ax);
      const sinX = Math.sin(ax);
      const y2 = y * cosX - z1 * sinX;
      const z2 = y * sinX + z1 * cosX;

      return { x: x1, y: y2, z: z2 };
    };

    // Geodesic 3D Lattice Points (Sphere)
    const sphereRadius = 45;
    const points = [];
    for (let phi = -60; phi <= 60; phi += 30) {
      const radPhi = (phi * Math.PI) / 180;
      const r = sphereRadius * Math.cos(radPhi);
      const y = sphereRadius * Math.sin(radPhi);
      for (let theta = 0; theta < 360; theta += 40) {
        const radTheta = (theta * Math.PI) / 180;
        points.push({
          x: r * Math.cos(radTheta),
          y: y,
          z: r * Math.sin(radTheta)
        });
      }
    }

    let angleY = 0;
    let angleX = 0.2;

    const render = () => {
      ctx.clearRect(0, 0, width, height);

      angleY += 0.015;
      const rotY = angleY + mouseRef.current.x * 0.4;
      const rotX = angleX + mouseRef.current.y * 0.3;

      // 1. Draw Outer Concentric 3D Gimbal Rings
      for (let r = 0; r < 2; r++) {
        const ringRadius = 60 + r * 14;
        const ringTilt = (r * Math.PI) / 3 + angleY * 0.3;
        ctx.beginPath();
        let started = false;

        for (let i = 0; i <= 32; i++) {
          const theta = (i / 32) * Math.PI * 2;
          const rx = ringRadius * Math.cos(theta);
          const ry = ringRadius * Math.sin(theta) * Math.cos(ringTilt);
          const rz = ringRadius * Math.sin(theta) * Math.sin(ringTilt);

          const rot = rotate(rx, ry, rz, rotX, rotY);
          const p = project(rot.x, rot.y, rot.z);

          if (p.visible) {
            if (!started) {
              ctx.moveTo(p.x, p.y);
              started = true;
            } else {
              ctx.lineTo(p.x, p.y);
            }
          }
        }
        ctx.strokeStyle = r === 0 ? 'rgba(6, 182, 212, 0.3)' : 'rgba(168, 85, 247, 0.25)';
        ctx.lineWidth = 1.2;
        ctx.setLineDash(r === 0 ? [3, 3] : []);
        ctx.stroke();
        ctx.setLineDash([]);
      }

      // 2. Project Geodesic Core Points & Connect Lines
      const projected = points.map((pt) => {
        const rot = rotate(pt.x, pt.y, pt.z, rotX, rotY);
        const p = project(rot.x, rot.y, rot.z);
        return { pt, rot, p };
      });

      // Connect nearby points
      ctx.lineWidth = 0.6;
      for (let i = 0; i < projected.length; i++) {
        for (let j = i + 1; j < Math.min(i + 4, projected.length); j++) {
          const p1 = projected[i];
          const p2 = projected[j];
          if (p1.p.visible && p2.p.visible && p1.rot.z > -20 && p2.rot.z > -20) {
            ctx.beginPath();
            ctx.moveTo(p1.p.x, p1.p.y);
            ctx.lineTo(p2.p.x, p2.p.y);
            ctx.strokeStyle = 'rgba(99, 102, 241, 0.18)';
            ctx.stroke();
          }
        }
      }

      // Draw Glowing Core Nodes
      projected.forEach(({ rot, p }) => {
        if (!p.visible) return;
        const isFront = rot.z > 0;
        ctx.beginPath();
        ctx.arc(p.x, p.y, (isFront ? 2.5 : 1.5) * p.scale, 0, Math.PI * 2);
        ctx.fillStyle = isFront ? '#38bdf8' : '#4f46e5';
        ctx.globalAlpha = isFront ? 0.9 : 0.3;
        ctx.fill();
        ctx.globalAlpha = 1.0;
      });

      // Center Specular Crystal Glow
      const centerProj = project(0, 0, 0);
      const radGrad = ctx.createRadialGradient(
        centerProj.x, centerProj.y, 2,
        centerProj.x, centerProj.y, 35
      );
      radGrad.addColorStop(0, 'rgba(56, 189, 248, 0.35)');
      radGrad.addColorStop(0.5, 'rgba(99, 102, 241, 0.15)');
      radGrad.addColorStop(1, 'rgba(2, 6, 23, 0)');
      ctx.fillStyle = radGrad;
      ctx.beginPath();
      ctx.arc(centerProj.x, centerProj.y, 35, 0, Math.PI * 2);
      ctx.fill();

      animId = requestAnimationFrame(render);
    };

    animId = requestAnimationFrame(render);

    return () => cancelAnimationFrame(animId);
  }, []);

  const handleMouseMove = (e) => {
    const rect = e.currentTarget.getBoundingClientRect();
    mouseRef.current = {
      x: ((e.clientX - rect.left) / rect.width - 0.5) * 2,
      y: ((e.clientY - rect.top) / rect.height - 0.5) * 2
    };
  };

  const handleMouseLeave = () => {
    mouseRef.current = { x: 0, y: 0 };
    setIsHovered(false);
  };

  return (
    <div 
      className="bg-slate-900/60 border border-cyan-500/30 rounded-2xl p-3 flex items-center justify-between backdrop-blur-md relative overflow-hidden group hover:border-cyan-400/60 transition-all select-none shadow-xl"
      onMouseMove={handleMouseMove}
      onMouseEnter={() => setIsHovered(true)}
      onMouseLeave={handleMouseLeave}
    >
      {/* Left Info Column */}
      <div className="z-10 space-y-1">
        <div className="flex items-center space-x-1.5 text-cyan-400 font-mono text-[10px] uppercase tracking-wider font-semibold">
          <span className="w-1.5 h-1.5 rounded-full bg-cyan-400 animate-ping" />
          <span>3D Cryptographic Enclave Sphere</span>
        </div>
        <div className="text-xs font-bold text-white font-mono flex items-center space-x-1.5">
          <Shield className="w-3.5 h-3.5 text-emerald-400" />
          <span>Hardware Root of Trust: Active</span>
        </div>
        <div className="text-[10px] font-mono text-slate-400 flex items-center space-x-2">
          <span className="text-emerald-400 font-semibold">HSM Quorum: 3/5</span>
          <span className="text-slate-600">|</span>
          <span className="text-purple-300">PQC ML-DSA-65</span>
        </div>
      </div>

      {/* 3D Canvas Orb */}
      <div className="relative w-40 h-28 flex items-center justify-center">
        <canvas
          ref={canvasRef}
          className="w-full h-full object-contain"
        />
      </div>
    </div>
  );
}
