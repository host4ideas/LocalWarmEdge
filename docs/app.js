/* Copyright 2026 host4ideas (https://github.com/host4ideas) · AGPL-3.0-only
 * Part of LocalWarmEdge by host4ideas — https://github.com/host4ideas/LocalWarmEdge
 * Additional attribution terms under GNU AGPL v3 section 7(b): see NOTICE. */
(function () {
  "use strict";

  var reduceMotion = window.matchMedia("(prefers-reduced-motion: reduce)").matches;

  // Scroll reveal
  var items = document.querySelectorAll(".reveal");
  if ("IntersectionObserver" in window && !reduceMotion) {
    var observer = new IntersectionObserver(function (entries) {
      entries.forEach(function (entry) {
        if (entry.isIntersecting) {
          entry.target.classList.add("in");
          observer.unobserve(entry.target);
        }
      });
    }, { rootMargin: "0px 0px -8% 0px", threshold: 0.08 });
    items.forEach(function (item) { observer.observe(item); });
  } else {
    items.forEach(function (item) { item.classList.add("in"); });
  }

  // Mobile navigation
  var toggle = document.querySelector(".nav-toggle");
  var links = document.getElementById("nav-links");
  if (toggle && links) {
    toggle.addEventListener("click", function () {
      var open = links.classList.toggle("open");
      toggle.setAttribute("aria-expanded", String(open));
    });
    links.addEventListener("click", function (event) {
      if (event.target.closest("a")) {
        links.classList.remove("open");
        toggle.setAttribute("aria-expanded", "false");
      }
    });
  }

  // Year
  var year = document.getElementById("year");
  if (year) year.textContent = String(new Date().getFullYear());

  // Soft hero glow that follows the pointer (desktop, motion-friendly only)
  var hero = document.querySelector(".hero");
  var heroBg = document.querySelector(".hero-bg");
  if (hero && heroBg && !reduceMotion && window.matchMedia("(pointer:fine)").matches) {
    hero.addEventListener("pointermove", function (event) {
      var rect = hero.getBoundingClientRect();
      var x = ((event.clientX - rect.left) / rect.width) * 100;
      var y = ((event.clientY - rect.top) / rect.height) * 100;
      heroBg.style.backgroundPosition = x.toFixed(1) + "% " + y.toFixed(1) + "%";
    }, { passive: true });
  }
})();
