// Hash-based page routing keeps the app compatible with direct file:// usage.
(function () {
  "use strict";

  var pageIds = ["home", "register", "request", "find", "admin"];
  var pages = document.querySelectorAll(".page");
  var navLinks = document.querySelectorAll(".nav-link");
  var sidebar = document.getElementById("sidebar");
  var menuToggle = document.getElementById("menu-toggle");

  function showPage() {
    var requestedPage = window.location.hash.slice(1);
    var pageId = pageIds.indexOf(requestedPage) !== -1 ? requestedPage : "home";

    pages.forEach(function (page) {
      var isActive = page.id === pageId;
      page.hidden = !isActive;
      if (isActive) {
        page.scrollIntoView({ block: "start" });
      }
    });

    navLinks.forEach(function (link) {
      var isActive = link.getAttribute("data-page") === pageId;
      link.classList.toggle("active", isActive);
      if (isActive) {
        link.setAttribute("aria-current", "page");
      } else {
        link.removeAttribute("aria-current");
      }
    });

    closeSidebar();
  }

  function closeSidebar() {
    sidebar.classList.remove("is-open");
    menuToggle.setAttribute("aria-expanded", "false");
    menuToggle.setAttribute("aria-label", "Open navigation");
  }

  // Invalid and empty hashes are normalized to the default home route.
  if (pageIds.indexOf(window.location.hash.slice(1)) === -1) {
    window.history.replaceState(null, "", window.location.pathname + window.location.search + "#home");
  }

  window.addEventListener("hashchange", showPage);
  showPage();

  menuToggle.addEventListener("click", function () {
    var isOpen = sidebar.classList.toggle("is-open");
    menuToggle.setAttribute("aria-expanded", String(isOpen));
    menuToggle.setAttribute("aria-label", isOpen ? "Close navigation" : "Open navigation");
  });
}());
