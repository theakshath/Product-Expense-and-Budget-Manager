import * as THREE from '../../node_modules/three/build/three.module.js';

const prefersReducedMotion = () =>
  window.matchMedia && window.matchMedia('(prefers-reduced-motion: reduce)').matches;

let rafId = null;
let renderer = null;
let scene = null;
let camera = null;
let resizeHandler = null;

export function initBackground3D() {
  const canvas = document.getElementById('bg-canvas');
  if (!canvas || prefersReducedMotion()) return;

  renderer = new THREE.WebGLRenderer({ canvas, alpha: true, antialias: true });
  renderer.setPixelRatio(Math.min(window.devicePixelRatio || 1, 2));
  renderer.setSize(window.innerWidth, window.innerHeight);

  scene = new THREE.Scene();
  camera = new THREE.PerspectiveCamera(45, window.innerWidth / window.innerHeight, 0.1, 100);
  camera.position.z = 18;

  const ambient = new THREE.AmbientLight(0x8dbba2, 0.8);
  const keyLight = new THREE.DirectionalLight(0xd6b779, 1.2);
  keyLight.position.set(6, 8, 10);
  scene.add(ambient, keyLight);

  const emeraldMat = new THREE.MeshStandardMaterial({
    color: 0x20a477,
    roughness: 0.35,
    metalness: 0.4,
    transparent: true,
    opacity: 0.22
  });
  const goldMat = new THREE.MeshStandardMaterial({
    color: 0xd6b779,
    roughness: 0.25,
    metalness: 0.75,
    transparent: true,
    opacity: 0.24
  });

  const torus = new THREE.Mesh(new THREE.TorusGeometry(3.2, 0.08, 16, 64), goldMat);
  torus.position.set(5.5, 2.2, -2);
  const ico = new THREE.Mesh(new THREE.IcosahedronGeometry(2.1, 0), emeraldMat);
  ico.position.set(-5.8, -2.5, -3);
  scene.add(torus, ico);

  const clock = new THREE.Clock();
  const animate = () => {
    rafId = requestAnimationFrame(animate);
    const t = clock.getElapsedTime();
    torus.rotation.x = t * 0.14;
    torus.rotation.y = t * 0.18;
    ico.rotation.y = -t * 0.12;
    ico.position.y = -2.5 + Math.sin(t * 0.6) * 0.35;
    renderer.render(scene, camera);
  };
  animate();

  resizeHandler = () => {
    if (!renderer || !camera) return;
    camera.aspect = window.innerWidth / window.innerHeight;
    camera.updateProjectionMatrix();
    renderer.setSize(window.innerWidth, window.innerHeight);
  };
  window.addEventListener('resize', resizeHandler);
}

export function destroyBackground3D() {
  if (rafId) cancelAnimationFrame(rafId);
  if (resizeHandler) window.removeEventListener('resize', resizeHandler);
  if (renderer) renderer.dispose();
  rafId = null;
  renderer = null;
  scene = null;
  camera = null;
}

export function animateViewEntrance(container) {
  if (!window.gsap || prefersReducedMotion()) return;
  const cards = container.querySelectorAll('.glass-card');
  if (cards.length > 0) {
    window.gsap.fromTo(
      cards,
      { opacity: 0, y: 14, rotateX: 4 },
      { opacity: 1, y: 0, rotateX: 0, duration: 0.42, stagger: 0.04, ease: 'power2.out' }
    );
  }
}

export function animateCounter(el, targetValue, formatter) {
  if (!el) return;
  if (!window.gsap || prefersReducedMotion()) {
    el.textContent = formatter(targetValue);
    return;
  }
  const obj = { val: 0 };
  window.gsap.to(obj, {
    val: Number(targetValue) || 0,
    duration: 0.65,
    ease: 'power2.out',
    onUpdate: () => {
      el.textContent = formatter(obj.val);
    }
  });
}

export function attachCardTilt(container) {
  if (prefersReducedMotion()) return;
  container.querySelectorAll('.tilt-card').forEach((card) => {
    card.addEventListener('mousemove', (e) => {
      const r = card.getBoundingClientRect();
      const x = (e.clientX - r.left) / r.width - 0.5;
      const y = (e.clientY - r.top) / r.height - 0.5;
      card.style.transform = `perspective(900px) rotateX(${(-y * 4).toFixed(2)}deg) rotateY(${(x * 4).toFixed(2)}deg) translateY(-2px)`;
    });
    card.addEventListener('mouseleave', () => {
      card.style.transform = 'perspective(900px) rotateX(0deg) rotateY(0deg) translateY(0px)';
    });
  });
}
