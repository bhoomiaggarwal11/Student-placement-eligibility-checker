// Base API URL served by Java AppServer on port 8080
const API_URL = "http://localhost:8080/api";

// Simple arrays to store data loaded from the Java backend
let allStudents = [];
let allCompanies = [];
let allSlots = [];

// ==========================================
// 1. NAVIGATION BETWEEN PAGES
// ==========================================
function showPage(pageName) {
  let pages = document.querySelectorAll(".page");
  for (let i = 0; i < pages.length; i++) {
    pages[i].classList.remove("active");
  }

  let activePage = document.getElementById("page-" + pageName);
  if (activePage) {
    activePage.classList.add("active");
  }

  let buttons = document.querySelectorAll(".nav-btn");
  for (let i = 0; i < buttons.length; i++) {
    if (buttons[i].getAttribute("data-page") === pageName) {
      buttons[i].classList.add("active");
    } else {
      buttons[i].classList.remove("active");
    }
  }

  // Update the top bar title
  let titles = {
    dashboard: "Dashboard",
    students: "Students",
    companies: "Companies",
    eligibility: "Eligibility Checker",
    scheduler: "Interview Scheduler"
  };
  setText("topbar-title", titles[pageName] || "PlacementHub");
}

// ==========================================
// 2. LOAD ALL DATA FROM JAVA SERVER
// ==========================================
async function loadAllData() {
  try {
    let stuRes = await fetch(API_URL + "/students");
    let cmpRes = await fetch(API_URL + "/companies");
    let statRes = await fetch(API_URL + "/stats");
    let slotRes = await fetch(API_URL + "/slots");

    allStudents = await stuRes.json();
    allCompanies = await cmpRes.json();
    let stats = await statRes.json();
    allSlots = await slotRes.json();

    updateDashboard(stats);
  } catch (err) {
    showToast("Cannot reach server. Is Java running on port 8080?", "err");
  }
}

function updateDashboard(stats) {
  let totalStu = allStudents.length;
  let totalCmp = allCompanies.length;
  let totalSlots = allSlots.length;
  let totalEligible = stats.eligibleStudents || 0;

  setText("stat-students", stats.totalStudents || 0);
  setText("stat-companies", stats.totalCompanies || 0);
  setText("stat-eligible", totalEligible);
  setText("stat-slots", stats.totalSlots || 0);

  if (totalStu === 1) {
    setText("stat-students-sub", "1 candidate enrolled");
    setText("students-desc", "1 student registered");
  } else {
    setText("stat-students-sub", totalStu + " candidates enrolled");
    setText("students-desc", totalStu + " students registered");
  }

  if (totalCmp === 1) {
    setText("companies-desc", "1 company registered");
  } else {
    setText("companies-desc", totalCmp + " companies registered");
  }

  setText("nav-stu-count", totalStu);
  setText("nav-cmp-count", totalCmp);
  setText("nav-slot-count", totalSlots);

  // Update progress bars (capped at 100%)
  setBarWidth("bar-students", Math.min(totalStu * 5, 100));
  setBarWidth("bar-companies", Math.min(totalCmp * 10, 100));
  if (totalStu > 0) {
    setBarWidth("bar-eligible", Math.round((totalEligible / totalStu) * 100));
  } else {
    setBarWidth("bar-eligible", 0);
  }
  setBarWidth("bar-slots", Math.min(totalSlots * 5, 100));

  renderDashboardTop();
  renderBranchDistribution();
  renderDashboardCompanies();
  renderStudentsTable(allStudents);
  renderCompaniesTable(allCompanies);
  renderSlotsTable();
  populateEligibilityDropdowns();
}

// ==========================================
// 3. DASHBOARD WIDGETS
// ==========================================
function renderDashboardTop() {
  let tbody = document.getElementById("dash-top-tbody");
  if (allStudents.length === 0) {
    tbody.innerHTML = emptyRow(7, "No students yet");
    return;
  }

  // Copy and sort students by CGPA (highest first)
  let sorted = allStudents.slice();
  sorted.sort(function (a, b) {
    return b.cgpa - a.cgpa;
  });

  let limit = Math.min(sorted.length, 6);
  let html = "";

  for (let i = 0; i < limit; i++) {
    let s = sorted[i];
    let backlogBadge = "";
    if (s.backlogs === 0) {
      backlogBadge = makeBadge("Clean", "badge-green");
    } else {
      backlogBadge = makeBadge(s.backlogs, "badge-red");
    }

    html +=
      "<tr>" +
      "<td><strong>#" + (i + 1) + "</strong></td>" +
      "<td><strong>" + escapeHtml(s.name) + "</strong><br><span class='sub-id'>" + escapeHtml(s.id) + "</span></td>" +
      "<td>" + makeBadge(escapeHtml(s.branch), "badge-blue") + "</td>" +
      "<td><strong>" + formatNumber(s.cgpa) + "</strong></td>" +
      "<td>" + scoreBadge(s.aptitudeScore) + "</td>" +
      "<td>" + scoreBadge(s.technicalScore) + "</td>" +
      "<td>" + backlogBadge + "</td>" +
      "</tr>";
  }

  tbody.innerHTML = html;
}

function renderBranchDistribution() {
  let box = document.getElementById("branch-dist-box");
  if (allStudents.length === 0) {
    box.innerHTML = "<p class='muted-text'>No student data available yet.</p>";
    return;
  }

  // Count students in each branch
  let counts = {};
  for (let i = 0; i < allStudents.length; i++) {
    let branch = allStudents[i].branch;
    if (counts[branch]) {
      counts[branch] = counts[branch] + 1;
    } else {
      counts[branch] = 1;
    }
  }

  // Find maximum count to calculate bar percentage
  let maxCount = 1;
  for (let key in counts) {
    if (counts[key] > maxCount) {
      maxCount = counts[key];
    }
  }

  let html = "";
  for (let branch in counts) {
    let count = counts[branch];
    let widthPercent = Math.round((count / maxCount) * 100);
    html +=
      "<div class='branch-row'>" +
      "<span class='branch-name'>" + escapeHtml(branch) + "</span>" +
      "<div class='branch-track'><div class='branch-fill' style='width:" + widthPercent + "%'></div></div>" +
      "<span class='branch-count'>" + count + "</span>" +
      "</div>";
  }

  box.innerHTML = html;
}

function renderDashboardCompanies() {
  let tbody = document.getElementById("dash-cmp-tbody");
  if (allCompanies.length === 0) {
    tbody.innerHTML = emptyRow(5, "No companies added yet");
    return;
  }

  let html = "";
  for (let i = 0; i < allCompanies.length; i++) {
    let c = allCompanies[i];

    // Count how many interview slots belong to this company
    let slotCount = 0;
    for (let j = 0; j < allSlots.length; j++) {
      if (allSlots[j].companyName === c.name) {
        slotCount = slotCount + 1;
      }
    }

    let branchText = "All Branches";
    if (c.branches && c.branches.length > 0) {
      branchText = c.branches.join(", ");
    }

    let slotBadge = "<span class='muted-text'>None</span>";
    if (slotCount > 0) {
      slotBadge = makeBadge(slotCount + " slots", "badge-green");
    }

    html +=
      "<tr>" +
      "<td><strong>" + escapeHtml(c.name) + "</strong><br><span class='sub-id'>" + escapeHtml(c.id) + "</span></td>" +
      "<td>" + makeBadge("Min " + formatNumber(c.minCgpa), "badge-blue") + "</td>" +
      "<td>" + makeBadge("Max " + c.maxBacklogs, "badge-gray") + "</td>" +
      "<td>" + escapeHtml(branchText) + "</td>" +
      "<td>" + slotBadge + "</td>" +
      "</tr>";
  }

  tbody.innerHTML = html;
}

// ==========================================
// 4. STUDENTS TABLE & CRUD
// ==========================================
function renderStudentsTable(list) {
  let tbody = document.getElementById("students-tbody");
  if (list.length === 0) {
    tbody.innerHTML = emptyRow(9, "No students found. Add one or import a CSV.");
    return;
  }

  let html = "";
  for (let i = 0; i < list.length; i++) {
    let s = list[i];
    let backlogHtml = "";
    if (s.backlogs === 0) {
      backlogHtml = makeBadge("0 Clean", "badge-green");
    } else {
      backlogHtml = makeBadge(s.backlogs + " active", "badge-red");
    }

    html +=
      "<tr>" +
      "<td><strong>" + escapeHtml(s.name) + "</strong><br><span class='sub-id'>" + escapeHtml(s.id) + "</span></td>" +
      "<td>" + makeBadge(escapeHtml(s.branch), "badge-blue") + "</td>" +
      "<td>" + s.semester + "</td>" +
      "<td><strong>" + formatNumber(s.cgpa) + "</strong></td>" +
      "<td>" + backlogHtml + "</td>" +
      "<td>" + scoreBadge(s.aptitudeScore) + "</td>" +
      "<td>" + scoreBadge(s.technicalScore) + "</td>" +
      "<td>" + escapeHtml(s.email) + "<br><span class='muted-text'>" + escapeHtml(s.phone || "") + "</span></td>" +
      "<td>" +
      "<div class='action-btns'>" +
      "<button class='btn btn-outline btn-sm' onclick=\"openEditStudent('" + escapeHtml(s.id) + "')\">Edit</button>" +
      "<button class='btn btn-danger btn-sm' onclick=\"deleteStudent('" + escapeHtml(s.id) + "')\">Delete</button>" +
      "</div>" +
      "</td>" +
      "</tr>";
  }

  tbody.innerHTML = html;
}

async function addStudent() {
  let payload = {
    id: getValue("as-id"),
    name: getValue("as-name"),
    email: getValue("as-email"),
    phone: getValue("as-phone") || "0000000000",
    branch: getValue("as-branch") || "CSE",
    semester: getValue("as-sem") || "1",
    cgpa: getValue("as-cgpa") || "0",
    backlogs: getValue("as-bl") || "0",
    aptitudeScore: getValue("as-apt") || "0",
    technicalScore: getValue("as-tech") || "0"
  };

  if (!payload.id || !payload.name || !payload.email) {
    showToast("ID, Name, and Email are required.", "err");
    return;
  }

  try {
    let response = await fetch(API_URL + "/students", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify(payload)
    });

    let data = await response.json();
    if (response.ok) {
      showToast(data.message, "ok");
      closeModal("m-add-student");
      clearFields(["as-id", "as-name", "as-email", "as-phone", "as-sem", "as-cgpa"]);
      setValue("as-bl", "0");
      setValue("as-apt", "0");
      setValue("as-tech", "0");
      loadAllData();
    } else {
      showToast(data.message || "Could not add student.", "err");
    }
  } catch (err) {
    showToast("Cannot reach server. Make sure Java Main is running on port 8080.", "err");
  }
}

function openEditStudent(studentId) {
  let student = null;
  for (let i = 0; i < allStudents.length; i++) {
    if (allStudents[i].id === studentId) {
      student = allStudents[i];
      break;
    }
  }
  if (!student) {
    return;
  }

  setValue("es-id", student.id);
  setValue("es-name", student.name);
  setValue("es-email", student.email);
  setValue("es-phone", student.phone || "");
  setValue("es-branch", student.branch);
  setValue("es-sem", student.semester);
  setValue("es-cgpa", student.cgpa);
  setValue("es-bl", student.backlogs);
  setValue("es-apt", student.aptitudeScore || 0);
  setValue("es-tech", student.technicalScore || 0);

  setText("edit-student-sub", "Editing: " + student.name + " (" + student.id + ")");
  openModal("m-edit-student");
}

async function updateStudent() {
  let id = getValue("es-id");
  let payload = {
    name: getValue("es-name"),
    email: getValue("es-email"),
    phone: getValue("es-phone") || "0000000000",
    branch: getValue("es-branch") || "CSE",
    semester: getValue("es-sem") || "1",
    cgpa: getValue("es-cgpa") || "0",
    backlogs: getValue("es-bl") || "0",
    aptitudeScore: getValue("es-apt") || "0",
    technicalScore: getValue("es-tech") || "0"
  };

  if (!payload.name || !payload.email) {
    showToast("Name and Email are required.", "err");
    return;
  }

  try {
    let response = await fetch(API_URL + "/students/" + encodeURIComponent(id), {
      method: "PUT",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify(payload)
    });

    let data = await response.json();
    if (response.ok) {
      showToast(data.message, "ok");
      closeModal("m-edit-student");
      loadAllData();
    } else {
      showToast(data.message || "Could not update student.", "err");
    }
  } catch (err) {
    showToast("Cannot reach server. Make sure Java Main is running on port 8080.", "err");
  }
}

async function deleteStudent(id) {
  if (!confirm("Delete student " + id + "?")) {
    return;
  }

  try {
    let response = await fetch(API_URL + "/students/" + encodeURIComponent(id), { method: "DELETE" });
    let data = await response.json();

    if (response.ok) {
      showToast(data.message, "ok");
      loadAllData();
    } else {
      showToast(data.message || "Could not delete student.", "err");
    }
  } catch (err) {
    showToast("Cannot reach server. Make sure Java Main is running on port 8080.", "err");
  }
}

// ==========================================
// 5. COMPANIES TABLE & CRUD
// ==========================================
function renderCompaniesTable(list) {
  let tbody = document.getElementById("companies-tbody");
  if (list.length === 0) {
    tbody.innerHTML = emptyRow(5, "No companies found. Add one to get started.");
    return;
  }

  let html = "";
  for (let i = 0; i < list.length; i++) {
    let c = list[i];
    let branchesHtml = "";
    if (c.branches && c.branches.length > 0) {
      for (let j = 0; j < c.branches.length; j++) {
        branchesHtml += makeBadge(escapeHtml(c.branches[j]), "badge-blue") + " ";
      }
    } else {
      branchesHtml = makeBadge("All Branches", "badge-gray");
    }

    html +=
      "<tr>" +
      "<td><strong>" + escapeHtml(c.name) + "</strong><br><span class='sub-id'>" + escapeHtml(c.id) + "</span></td>" +
      "<td>" + makeBadge("Min " + formatNumber(c.minCgpa), "badge-blue") + "</td>" +
      "<td>" + makeBadge("Max " + c.maxBacklogs, "badge-gray") + "</td>" +
      "<td>" + branchesHtml + "</td>" +
      "<td><button class='btn btn-danger btn-sm' onclick=\"deleteCompany('" + escapeHtml(c.id) + "')\">Delete</button></td>" +
      "</tr>";
  }

  tbody.innerHTML = html;
}

async function addCompany() {
  let payload = {
    id: getValue("ac-id"),
    name: getValue("ac-name"),
    minCgpa: getValue("ac-cgpa") || "0",
    maxBacklogs: getValue("ac-bl") || "0",
    branches: getValue("ac-br")
  };

  if (!payload.id || !payload.name) {
    showToast("Company ID and Name are required.", "err");
    return;
  }

  try {
    let response = await fetch(API_URL + "/companies", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify(payload)
    });

    let data = await response.json();
    if (response.ok) {
      showToast(data.message, "ok");
      closeModal("m-add-company");
      clearFields(["ac-id", "ac-name", "ac-cgpa", "ac-br"]);
      setValue("ac-bl", "0");
      loadAllData();
    } else {
      showToast(data.message || "Could not add company.", "err");
    }
  } catch (err) {
    showToast("Cannot reach server. Make sure Java Main is running on port 8080.", "err");
  }
}

async function deleteCompany(id) {
  if (!confirm("Delete company " + id + "?")) {
    return;
  }

  try {
    let response = await fetch(API_URL + "/companies/" + encodeURIComponent(id), { method: "DELETE" });
    let data = await response.json();

    if (response.ok) {
      showToast(data.message, "ok");
      loadAllData();
    } else {
      showToast(data.message || "Could not delete company.", "err");
    }
  } catch (err) {
    showToast("Cannot reach server. Make sure Java Main is running on port 8080.", "err");
  }
}

// ==========================================
// 6. ELIGIBILITY CHECKER
// ==========================================
function populateEligibilityDropdowns() {
  let stuSelect = document.getElementById("elig-stu-select");
  let cmpSelect = document.getElementById("elig-cmp-select");

  let oldStu = stuSelect.value;
  let oldCmp = cmpSelect.value;

  let stuHtml = "";
  for (let i = 0; i < allStudents.length; i++) {
    let s = allStudents[i];
    stuHtml +=
      "<option value='" + escapeHtml(s.id) + "'>" +
      escapeHtml(s.name) + " - " + escapeHtml(s.branch) + " (" + formatNumber(s.cgpa) + " CGPA)" +
      "</option>";
  }
  stuSelect.innerHTML = stuHtml;

  let cmpHtml = "";
  for (let i = 0; i < allCompanies.length; i++) {
    let c = allCompanies[i];
    cmpHtml +=
      "<option value='" + escapeHtml(c.id) + "'>" +
      escapeHtml(c.name) + " (Min " + formatNumber(c.minCgpa) + " CGPA)" +
      "</option>";
  }
  cmpSelect.innerHTML = cmpHtml;

  if (oldStu) stuSelect.value = oldStu;
  if (oldCmp) cmpSelect.value = oldCmp;

  if (allStudents.length > 0 && allCompanies.length > 0) {
    evaluateEligibility();
  }
}

async function evaluateEligibility() {
  let stuId = getValue("elig-stu-select");
  let cmpId = getValue("elig-cmp-select");

  let student = findById(allStudents, stuId);
  let company = findById(allCompanies, cmpId);

  if (!student || !company) {
    return;
  }

  // Check all 3 rules with simple if-else conditions
  let cgpaPass = parseFloat(student.cgpa) >= parseFloat(company.minCgpa);
  let backlogPass = parseInt(student.backlogs) <= parseInt(company.maxBacklogs);
  let branchPass = false;

  if (!company.branches || company.branches.length === 0) {
    branchPass = true;
  } else {
    for (let i = 0; i < company.branches.length; i++) {
      if (company.branches[i] === student.branch) {
        branchPass = true;
        break;
      }
    }
  }

  let isEligible = cgpaPass && backlogPass && branchPass;
  let allowedText = company.branches && company.branches.length > 0 ? company.branches.join(", ") : "All";

  let resultHtml =
    buildCriteriaRow("CGPA", formatNumber(student.cgpa) + " vs required " + formatNumber(company.minCgpa), cgpaPass) +
    buildCriteriaRow("Backlogs", student.backlogs + " active, max " + company.maxBacklogs, backlogPass) +
    buildCriteriaRow("Branch", student.branch + " (Allowed: " + allowedText + ")", branchPass);

  if (isEligible) {
    resultHtml +=
      "<div class='verdict-box verdict-pass'>" +
      "Eligible for this Drive" +
      "<div class='verdict-reason'>" + escapeHtml(student.name) + " qualifies for " + escapeHtml(company.name) + "</div>" +
      "</div>";
  } else {
    let reason = "Branch is not in eligible list.";
    if (!cgpaPass) {
      reason = "CGPA is below the minimum requirement.";
    } else if (!backlogPass) {
      reason = "Too many active backlogs.";
    }

    resultHtml +=
      "<div class='verdict-box verdict-fail'>" +
      "Does Not Meet Criteria" +
      "<div class='verdict-reason'>" + reason + "</div>" +
      "</div>";
  }

  document.getElementById("elig-result-box").innerHTML = resultHtml;
  setText("elig-cmp-title", "Shortlisted for " + company.name);

  // Fetch shortlisted students from backend API
  let response = await fetch(API_URL + "/eligible?companyId=" + encodeURIComponent(company.id));
  let eligibleList = await response.json();

  setText("elig-count-badge", eligibleList.length + " candidates");

  let tbody = document.getElementById("elig-tbody");
  if (eligibleList.length === 0) {
    tbody.innerHTML = emptyRow(5, "No eligible candidates found for this company.");
    return;
  }

  eligibleList.sort(function (a, b) {
    return b.cgpa - a.cgpa;
  });

  let rowsHtml = "";
  for (let i = 0; i < eligibleList.length; i++) {
    let x = eligibleList[i];
    let blBadge = x.backlogs === 0 ? makeBadge("Clean", "badge-green") : makeBadge(x.backlogs, "badge-red");
    rowsHtml +=
      "<tr>" +
      "<td><strong>#" + (i + 1) + "</strong></td>" +
      "<td><strong>" + escapeHtml(x.name) + "</strong><br><span class='sub-id'>" + escapeHtml(x.id) + "</span></td>" +
      "<td>" + makeBadge(escapeHtml(x.branch), "badge-blue") + "</td>" +
      "<td><strong>" + formatNumber(x.cgpa) + "</strong></td>" +
      "<td>" + blBadge + "</td>" +
      "</tr>";
  }

  tbody.innerHTML = rowsHtml;
}

function buildCriteriaRow(label, detail, passed) {
  let badge = passed ? makeBadge("PASS", "badge-green") : makeBadge("FAIL", "badge-red");
  return (
    "<div class='criteria-row'>" +
    "<div><strong>" + label + ":</strong> " + escapeHtml(detail) + "</div>" +
    badge +
    "</div>"
  );
}

// ==========================================
// 7. INTERVIEW SCHEDULER
// ==========================================
function renderSlotsTable() {
  let count = allSlots.length;
  setText("kpi-slots", count);
  setText("slot-count-badge", count + " slots");
  setText("nav-slot-count", count);

  let tbody = document.getElementById("slots-tbody");
  if (count === 0) {
    tbody.innerHTML = emptyRow(7, "No interview slots scheduled yet.");
    return;
  }

  let html = "";
  for (let i = 0; i < allSlots.length; i++) {
    let slot = allSlots[i];
    html +=
      "<tr>" +
      "<td><span class='sub-id'>" + escapeHtml(slot.slotId) + "</span></td>" +
      "<td><strong>" + escapeHtml(slot.studentName) + "</strong><br><span class='sub-id'>" + escapeHtml(slot.studentId) + "</span></td>" +
      "<td>" + escapeHtml(slot.companyName) + "</td>" +
      "<td>" + makeBadge(escapeHtml(slot.roundName), "badge-blue") + "</td>" +
      "<td>" + makeBadge(escapeHtml(slot.room), "badge-gray") + "</td>" +
      "<td>" + escapeHtml(slot.timeSlot) + "</td>" +
      "<td>" + escapeHtml(slot.date) + "</td>" +
      "</tr>";
  }

  tbody.innerHTML = html;
}

async function clearAllSlots() {
  if (!confirm("Clear ALL interview slots?")) {
    return;
  }

  try {
    let response = await fetch(API_URL + "/slots/clear", { method: "DELETE" });
    let data = await response.json();

    if (response.ok) {
      showToast(data.message, "info");
      loadAllData();
    } else {
      showToast(data.message || "Could not clear slots.", "err");
    }
  } catch (err) {
    showToast("Cannot reach server. Make sure Java Main is running on port 8080.", "err");
  }
}

// ==========================================
// 8. SEARCH & CSV IMPORT
// ==========================================
function searchRecords() {
  let query = getValue("search-input").toLowerCase();

  if (!query) {
    renderStudentsTable(allStudents);
    renderCompaniesTable(allCompanies);
    return;
  }

  let filteredStudents = [];
  for (let i = 0; i < allStudents.length; i++) {
    let s = allStudents[i];
    let text = (s.id + " " + s.name + " " + s.branch + " " + s.email).toLowerCase();
    if (text.indexOf(query) !== -1) {
      filteredStudents.push(s);
    }
  }
  renderStudentsTable(filteredStudents);

  let filteredCompanies = [];
  for (let i = 0; i < allCompanies.length; i++) {
    let c = allCompanies[i];
    let text = (c.id + " " + c.name).toLowerCase();
    if (text.indexOf(query) !== -1) {
      filteredCompanies.push(c);
    }
  }
  renderCompaniesTable(filteredCompanies);
}

async function importStudentCsv(input) {
  let file = input.files[0];
  if (!file) {
    return;
  }

  let csvText = await file.text();
  input.value = "";
  showToast("Importing students...", "info");

  try {
    let response = await fetch(API_URL + "/students/import-csv", {
      method: "POST",
      headers: { "Content-Type": "text/plain" },
      body: csvText
    });

    let data = await response.json();
    if (response.ok) {
      showToast(data.message, "ok");
      loadAllData();
    } else {
      showToast(data.message || "CSV import failed.", "err");
    }
  } catch (err) {
    showToast("Cannot reach server. Make sure Java Main is running on port 8080.", "err");
  }
}

async function importCompanyCsv(input) {
  let file = input.files[0];
  if (!file) {
    return;
  }

  let csvText = await file.text();
  input.value = "";
  showToast("Importing companies...", "info");

  try {
    let response = await fetch(API_URL + "/companies/import-csv", {
      method: "POST",
      headers: { "Content-Type": "text/plain" },
      body: csvText
    });

    let data = await response.json();
    if (response.ok) {
      showToast(data.message, "ok");
      loadAllData();
    } else {
      showToast(data.message || "CSV import failed.", "err");
    }
  } catch (err) {
    showToast("Cannot reach server. Make sure Java Main is running on port 8080.", "err");
  }
}

// ==========================================
// 9. MODALS, TOASTS & SIMPLE HELPERS
// ==========================================
function openModal(id) {
  document.getElementById(id).classList.add("show");
}

function closeModal(id) {
  document.getElementById(id).classList.remove("show");
}

// Close modal when clicking outside the dialog box
document.addEventListener("click", function (event) {
  if (event.target.classList.contains("modal-overlay")) {
    event.target.classList.remove("show");
  }
});

function showToast(message, type) {
  let box = document.getElementById("toast-box");
  let toast = document.createElement("div");
  toast.className = "toast " + (type || "info");
  toast.textContent = message;
  box.appendChild(toast);

  setTimeout(function () {
    toast.remove();
  }, 3000);
}

function scoreBadge(score) {
  let n = parseInt(score) || 0;
  if (n >= 85) return makeBadge(n + "%", "badge-green");
  if (n >= 70) return makeBadge(n + "%", "badge-blue");
  if (n >= 50) return makeBadge(n + "%", "badge-amber");
  return makeBadge(n + "%", "badge-red");
}

function makeBadge(text, className) {
  return "<span class='badge " + className + "'>" + text + "</span>";
}

function emptyRow(colspan, message) {
  return "<tr><td colspan='" + colspan + "' class='empty-cell'>" + message + "</td></tr>";
}

function formatNumber(num) {
  return parseFloat(num).toFixed(2);
}

function findById(list, id) {
  for (let i = 0; i < list.length; i++) {
    if (list[i].id === id) {
      return list[i];
    }
  }
  return null;
}

function getValue(id) {
  let el = document.getElementById(id);
  return el ? el.value.trim() : "";
}

function setValue(id, val) {
  let el = document.getElementById(id);
  if (el) el.value = val;
}

function setText(id, val) {
  let el = document.getElementById(id);
  if (el) el.textContent = val;
}

function clearFields(ids) {
  for (let i = 0; i < ids.length; i++) {
    let el = document.getElementById(ids[i]);
    if (el) el.value = "";
  }
}

function setBarWidth(id, percent) {
  let el = document.getElementById(id);
  if (el) el.style.width = percent + "%";
}

function escapeHtml(str) {
  if (str === null || str === undefined) {
    return "";
  }
  return String(str)
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;")
    .replace(/'/g, "&#39;");
}

// Load initial data when the page finishes loading
window.onload = loadAllData;
