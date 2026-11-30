import React, { useRef, useEffect } from 'react';

export default function AuthParticleBackdrop3D() {
  const canvasRef = useRef(null);
  const mouseRef = useRef({ x: 0, y: 0, targetX: 0, targetY: 0 });

  useEffect(() => {
    const canvas = canvasRef.current;
    if (!canvas) return;
    const ctx = canvas.getContext('2d');

    let animId;
    let width = (canvas.width = window.innerWidth);
    let height = (canvas.height = window.innerHeight);

    const handleResize = () => {
      if (!canvas) return;
      width = canvas.width = window.innerWidth;
      height = canvas.height = window.innerHeight;
    };
    window.addEventListener('resize', handleResize);

    const handleMouseMove = (e) => {
      // Normalized mouse coordinates from -1 to 1
      mouseRef.current.targetX = (e.clientX / width - 0.5) * 2;
      mouseRef.current.targetY = (e.clientY / height - 0.5) * 2;
    };
    window.addEventListener('mousemove', handleMouseMove);

    // 3D Particles forming a rotating cryptographic constellation
    const particleCount = 75;
    const particles = [];
    for (let i = 0; i < particleCount; i++) {
      particles.push({
        x: (Math.random() - 0.5) * 1200,
        y: (Math.random() - 0.5) * 900,
        z: Math.random() * 800 - 400,
        vx: (Math.random() - 0.5) * 0.4,
        vy: (Math.random() - 0.5) * 0.4,
        vz: (Math.random() - 0.5) * 0.4,
        size: Math.random() * 2.2 + 0.8,
        color: i % 4 === 0 ? '#06b6d4' : i % 4 === 1 ? '#6366f1' : i % 4 === 2 ? '#10b981' : '#a855f7'
      });
    }

    // 3D Floating Cryptographic Tokens
    const cryptoNodes = [
      { text: 'Argon2id (m=64M, t=3, p=4)', x: -380, y: -220, z: -100, color: '#06b6d4' },
      { text: 'W3C WebAuthn Level 3 (Passkey)', x: 420, y: -260, z: 80, color: '#10b981' },
      { text: 'NIST ML-DSA-65 (Post-Quantum)', x: -440, y: 240, z: 60, color: '#a855f7' },
      { text: 'Thales Luna 7 HSM Quorum 3/5', x: 390, y: 220, z: -80, color: '#6366f1' },
      { text: 'TLS 1.3 / RFC 8446 PFS', x: 0, y: -310, z: 120, color: '#38bdf8' }
    ];

    let angleY = 0;
    let angleX = 0;

    // 3D Perspective Projection
    const fov = 420;
    const project = (x, y, z) => {
      const distance = 600 + z;
      const scale = distance > 0 ? fov / distance : 0;
      return {
        x: width / 2 + x * scale,
        y: height / 2 + y * scale,
        scale,
        depth: z,
        visible: distance > 20
      };
    };

    // 3D Rotation Matrix
    const rotate = (x, y, z, ax, ay) => {
      // Rotate around Y
      const cosY = Math.cos(ay);
      const sinY = Math.sin(ay);
      const x1 = x * cosY + z * sinY;
      const z1 = -x * sinY + z * cosY;

      // Rotate around X
      const cosX = Math.cos(ax);
      const sinX = Math.sin(ax);
      const y2 = y * cosX - z1 * sinX;
      const z2 = y * sinX + z1 * cosX;

      return { x: x1, y: y2, z: z2 };
    };

    // Geodesic 3D Rings in center
    const ringSegments = 36;
    const ringRadius = 260;

    const render = () => {
      ctx.clearRect(0, 0, width, height);

      // Smooth mouse parallax lerp
      mouseRef.current.x += (mouseRef.current.targetX - mouseRef.current.x) * 0.05;
      mouseRef.current.y += (mouseRef.current.targetY - mouseRef.current.y) * 0.05;

      angleY += 0.003;
      const rotY = angleY + mouseRef.current.x * 0.25;
      const rotX = mouseRef.current.y * 0.18 + 0.12;

      // 1. Draw 3D Rotating Geodesic Security Rings
      for (let rIdx = 0; rIdx < 3; rIdx++) {
        const ringAngleOffset = rIdx * (Math.PI / 3);
        ctx.beginPath();
        let started = false;

        for (let i = 0; i <= ringSegments; i++) {
          const theta = (i / ringSegments) * Math.PI * 2;
          const rx = ringRadius * Math.cos(theta);
          const ry = ringRadius * Math.sin(theta) * Math.cos(ringAngleOffset);
          const rz = ringRadius * Math.sin(theta) * Math.sin(ringAngleOffset);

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

        ctx.strokeStyle = rIdx === 0 ? 'rgba(6, 182, 212, 0.12)' : rIdx === 1 ? 'rgba(99, 102, 241, 0.1)' : 'rgba(16, 185, 129, 0.08)';
        ctx.lineWidth = 1.2;
        ctx.stroke();
      }

      // 2. Update and Project 3D Particles
      const projected = [];
      particles.forEach((p) => {
        p.x += p.vx;
        p.y += p.vy;
        p.z += p.vz;

        // Wrap around 3D boundary
        if (p.x > 600) p.x = -600;
        if (p.x < -600) p.x = 600;
        if (p.y > 450) p.y = -450;
        if (p.y < -450) p.y = 450;
        if (p.z > 400) p.z = -400;
        if (p.z < -400) p.z = 400;

        const rot = rotate(p.x, p.y, p.z, rotX, rotY);
        const proj = project(rot.x, rot.y, rot.z);
        if (proj.visible) {
          projected.push({ p, rot, proj });
        }
      });

      // Sort by depth (back to front)
      projected.sort((a, b) => b.rot.z - a.rot.z);

      // Draw Proximity 3D Constellation Lines
      ctx.lineWidth = 0.8;
      for (let i = 0; i < projected.length; i++) {
        for (let j = i + 1; j < Math.min(i + 5, projected.length); j++) {
          const dx = projected[i].rot.x - projected[j].rot.x;
          const dy = projected[i].rot.y - projected[j].rot.y;
          const dz = projected[i].rot.z - projected[j].rot.z;
          const dist = Math.sqrt(dx * dx + dy * dy + dz * dz);

          if (dist < 180) {
            const alpha = (1 - dist / 180) * 0.18;
            ctx.beginPath();
            ctx.moveTo(projected[i].proj.x, projected[i].proj.y);
            ctx.lineTo(projected[j].proj.x, projected[j].proj.y);
            ctx.strokeStyle = `rgba(99, 102, 241, ${alpha})`;
            ctx.stroke();
          }
        }
      }

      // Draw Particles with Glowing Neon Halos
      projected.forEach(({ p, rot, proj }) => {
        const depthAlpha = Math.max(0.15, (rot.z + 400) / 800);
        ctx.beginPath();
        ctx.arc(proj.x, proj.y, p.size * proj.scale, 0, Math.PI * 2);
        ctx.fillStyle = p.color;
        ctx.globalAlpha = depthAlpha * 0.85;
        ctx.shadowColor = p.color;
        ctx.shadowBlur = 8;
        ctx.fill();
        ctx.shadowBlur = 0;
        ctx.globalAlpha = 1.0;
      });

      // 3. Draw 3D Cryptographic Floating Tokens
      cryptoNodes.forEach((node, idx) => {
        const nodeAngle = angleY * 0.7 + (idx * Math.PI * 2) / cryptoNodes.length;
        const orbitR = 340;
        const nx = Math.cos(nodeAngle) * orbitR;
        const nz = Math.sin(nodeAngle) * orbitR;
        const ny = node.y + Math.sin(angleY * 2 + idx) * 25;

        const rot = rotate(nx, ny, nz, rotX, rotY);
        const proj = project(rot.x, rot.y, rot.z);

        if (proj.visible && rot.z > -100) {
          const alpha = Math.max(0.25, (rot.z + 200) / 400);

          // Node Marker
          ctx.beginPath();
          ctx.arc(proj.x, proj.y, 4 * proj.scale, 0, Math.PI * 2);
          ctx.fillStyle = node.color;
          ctx.shadowColor = node.color;
          ctx.shadowBlur = 10;
          ctx.fill();
          ctx.shadowBlur = 0;

          // Hologram Text Badge
          ctx.font = 'bold 9px JetBrains Mono, monospace';
          ctx.fillStyle = node.color;
          ctx.globalAlpha = alpha * 0.8;
          ctx.fillText(node.text, proj.x + 8, proj.y + 3);
          ctx.globalAlpha = 1.0;
        }
      });

      animId = requestAnimationFrame(render);
    };

    animId = requestAnimationFrame(render);

    return () => {
      cancelAnimationFrame(animId);
      window.removeEventListener('resize', handleResize);
      window.removeEventListener('mousemove', handleMouseMove);
    };
  }, []);

  return (
    <canvas
      ref={canvasRef}
      className="absolute inset-0 w-full h-full pointer-events-none z-0"
    />
  );
}
