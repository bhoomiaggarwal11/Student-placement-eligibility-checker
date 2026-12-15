// Base API URL served by Java AppServer on port 8080
const API_URL = "http://localhost:8080/api";

// Simple arrays to store data
let allStudents = [];
let allCompanies = [];
let allSlots = [];

// True when opened on GitHub Pages (or when Java server is offline)
let isDemoMode = false;
let sortStudentsByRank = false;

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
// 2. LOAD DATA (JAVA SERVER OR BROWSER DEMO)
// ==========================================
function isRunningLocally() {
  let host = window.location.hostname;
  return host === "localhost" || host === "127.0.0.1";
}

async function loadAllData() {
  if (!isRunningLocally()) {
    loadDemoData();
    return;
  }

  try {
    let stuRes = await fetch(API_URL + "/students");
    let cmpRes = await fetch(API_URL + "/companies");
    let statRes = await fetch(API_URL + "/stats");
    let slotRes = await fetch(API_URL + "/slots");

    allStudents = await stuRes.json();
    allCompanies = await cmpRes.json();
    let stats = await statRes.json();
    allSlots = await slotRes.json();

    isDemoMode = false;
    updateModeBadge("Live");
    updateDashboard(stats);
  } catch (err) {
    // If Java server is not running locally, switch to browser demo mode
    loadDemoData();
  }
}

function loadDemoData() {
  isDemoMode = true;
  updateModeBadge("Live");

  let savedStu = localStorage.getItem("ph_students_v3");
  let savedCmp = localStorage.getItem("ph_companies_v3");
  let savedSlots = localStorage.getItem("ph_slots_v3");

  if (savedStu) {
    allStudents = JSON.parse(savedStu);
  } else {
    allStudents = [];
    localStorage.setItem("ph_students_v3", JSON.stringify(allStudents));
  }

  if (savedCmp) {
    allCompanies = JSON.parse(savedCmp);
  } else {
    allCompanies = [];
    localStorage.setItem("ph_companies_v3", JSON.stringify(allCompanies));
  }

  if (savedSlots) {
    allSlots = JSON.parse(savedSlots);
  } else {
    allSlots = [];
    localStorage.setItem("ph_slots_v3", JSON.stringify(allSlots));
  }

  let stats = computeLocalStats();
  updateDashboard(stats);
}

function saveDemoData() {
  localStorage.setItem("ph_students_v3", JSON.stringify(allStudents));
  localStorage.setItem("ph_companies_v3", JSON.stringify(allCompanies));
  localStorage.setItem("ph_slots_v3", JSON.stringify(allSlots));
}

function computeLocalStats() {
  let eligibleCount = 0;
  for (let i = 0; i < allStudents.length; i++) {
    let student = allStudents[i];
    let qualifiedAny = false;
    for (let j = 0; j < allCompanies.length; j++) {
      if (checkStudentEligible(student, allCompanies[j])) {
        qualifiedAny = true;
        break;
      }
    }
    if (qualifiedAny) {
      eligibleCount = eligibleCount + 1;
    }
  }

  let totalIneligible = allStudents.length - eligibleCount;

  return {
    totalStudents: allStudents.length,
    totalCompanies: allCompanies.length,
    totalSlots: allSlots.length,
    eligibleStudents: eligibleCount,
    ineligibleStudents: totalIneligible
  };
}

function countCompanyEligibility(company) {
  let eligible = 0;
  for (let i = 0; i < allStudents.length; i++) {
    if (checkStudentEligible(allStudents[i], company)) {
      eligible = eligible + 1;
    }
  }
  return {
    eligible: eligible,
    ineligible: allStudents.length - eligible
  };
}

function rankStudentsByCgpa(list) {
  let sorted = list.slice();
  sorted.sort(function (a, b) {
    let diff = parseFloat(b.cgpa) - parseFloat(a.cgpa);
    if (diff !== 0) {
      return diff;
    }
    return parseInt(a.backlogs) - parseInt(b.backlogs);
  });
  return sorted;
}

function getStudentRankMap() {
  let ranked = rankStudentsByCgpa(allStudents);
  let rankMap = {};
  for (let i = 0; i < ranked.length; i++) {
    rankMap[ranked[i].id] = i + 1;
  }
  return rankMap;
}

function updateModeBadge(label) {
  let pill = document.querySelector(".live-pill");
  if (pill) {
    pill.textContent = label;
  }
}

function updateDashboard(stats) {
  let totalStu = allStudents.length;
  let totalCmp = allCompanies.length;
  let totalSlots = allSlots.length;
  let localStats = computeLocalStats();
  let totalEligible = localStats.eligibleStudents;
  let totalIneligible = localStats.ineligibleStudents;

  setText("stat-students", totalStu);
  setText("stat-companies", totalCmp);
  setText("stat-eligible", totalEligible);
  setText("stat-ineligible", totalIneligible);
  setText("stat-slots", totalSlots);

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

  setBarWidth("bar-students", Math.min(totalStu * 5, 100));
  setBarWidth("bar-companies", Math.min(totalCmp * 10, 100));
  if (totalStu > 0) {
    setBarWidth("bar-eligible", Math.round((totalEligible / totalStu) * 100));
    setBarWidth("bar-ineligible", Math.round((totalIneligible / totalStu) * 100));
  } else {
    setBarWidth("bar-eligible", 0);
    setBarWidth("bar-ineligible", 0);
  }
  setBarWidth("bar-slots", Math.min(totalSlots * 5, 100));

  renderDashboardTop();
  renderBranchDistribution();
  renderDashboardCompanies();
  searchRecords();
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

  let sorted = rankStudentsByCgpa(allStudents);
  let html = "";

  for (let i = 0; i < sorted.length; i++) {
    let s = sorted[i];
    let backlogBadge = "";
    if (parseInt(s.backlogs) === 0) {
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

  let counts = {};
  for (let i = 0; i < allStudents.length; i++) {
    let branch = allStudents[i].branch;
    if (counts[branch]) {
      counts[branch] = counts[branch] + 1;
    } else {
      counts[branch] = 1;
    }
  }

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
    tbody.innerHTML = emptyRow(7, "No companies added yet");
    return;
  }

  let html = "";
  for (let i = 0; i < allCompanies.length; i++) {
    let c = allCompanies[i];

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

    let counts = countCompanyEligibility(c);

    html +=
      "<tr>" +
      "<td><strong>" + escapeHtml(c.name) + "</strong><br><span class='sub-id'>" + escapeHtml(c.id) + "</span></td>" +
      "<td>" + makeBadge("Min " + formatNumber(c.minCgpa), "badge-blue") + "</td>" +
      "<td>" + makeBadge("Max " + c.maxBacklogs, "badge-gray") + "</td>" +
      "<td>" + escapeHtml(branchText) + "</td>" +
      "<td>" + makeBadge(counts.eligible + " Eligible", "badge-green") + "</td>" +
      "<td>" + makeBadge(counts.ineligible + " Ineligible", "badge-red") + "</td>" +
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
    tbody.innerHTML = emptyRow(10, "No students found. Add one, adjust filters, or import a CSV.");
    return;
  }

  let rankMap = getStudentRankMap();
  let html = "";
  for (let i = 0; i < list.length; i++) {
    let s = list[i];
    let backlogHtml = "";
    if (parseInt(s.backlogs) === 0) {
      backlogHtml = makeBadge("0 Clean", "badge-green");
    } else {
      backlogHtml = makeBadge(s.backlogs + " active", "badge-red");
    }

    let rankNum = rankMap[s.id] || (i + 1);

    html +=
      "<tr>" +
      "<td><strong>#" + rankNum + "</strong></td>" +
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

function validateStudentPayload(payload, requireId) {
  if (requireId && !payload.id) {
    return "Student ID is required.";
  }
  if (!payload.name || payload.name.length < 2) {
    return "Name must be at least 2 characters.";
  }
  if (!payload.email || !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(payload.email)) {
    return "Please enter a valid email address.";
  }
  if (!payload.branch) {
    return "Branch is required.";
  }
  let sem = parseInt(payload.semester);
  if (isNaN(sem) || sem < 1 || sem > 8) {
    return "Semester must be between 1 and 8.";
  }
  let cgpa = parseFloat(payload.cgpa);
  if (isNaN(cgpa) || cgpa < 0 || cgpa > 10) {
    return "CGPA must be between 0 and 10.";
  }
  let bl = parseInt(payload.backlogs);
  if (isNaN(bl) || bl < 0) {
    return "Backlogs cannot be negative.";
  }
  let apt = parseInt(payload.aptitudeScore);
  if (isNaN(apt) || apt < 0 || apt > 100) {
    return "Aptitude score must be between 0 and 100.";
  }
  let tech = parseInt(payload.technicalScore);
  if (isNaN(tech) || tech < 0 || tech > 100) {
    return "Technical score must be between 0 and 100.";
  }
  return null;
}

async function addStudent() {
  let payload = {
    id: getValue("as-id").toUpperCase(),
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

  let validationError = validateStudentPayload(payload, true);
  if (validationError) {
    showToast(validationError, "err");
    return;
  }

  if (isDemoMode) {
    if (findById(allStudents, payload.id)) {
      showToast("Student ID already exists.", "err");
      return;
    }

    let newStudent = {
      id: payload.id,
      name: payload.name,
      email: payload.email,
      phone: payload.phone,
      branch: payload.branch.toUpperCase(),
      semester: parseInt(payload.semester),
      cgpa: parseFloat(payload.cgpa),
      backlogs: parseInt(payload.backlogs),
      aptitudeScore: parseInt(payload.aptitudeScore),
      technicalScore: parseInt(payload.technicalScore)
    };

    allStudents.push(newStudent);
    saveDemoData();
    showToast("Student added successfully.", "ok");
    closeModal("m-add-student");
    clearFields(["as-id", "as-name", "as-email", "as-phone", "as-sem", "as-cgpa"]);
    setValue("as-bl", "0");
    setValue("as-apt", "0");
    setValue("as-tech", "0");
    updateDashboard(computeLocalStats());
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
  let student = findById(allStudents, studentId);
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

  let validationError = validateStudentPayload(payload, false);
  if (validationError) {
    showToast(validationError, "err");
    return;
  }

  if (isDemoMode) {
    let student = findById(allStudents, id);
    if (!student) {
      showToast("Student not found.", "err");
      return;
    }

    student.name = payload.name;
    student.email = payload.email;
    student.phone = payload.phone;
    student.branch = payload.branch.toUpperCase();
    student.semester = parseInt(payload.semester);
    student.cgpa = parseFloat(payload.cgpa);
    student.backlogs = parseInt(payload.backlogs);
    student.aptitudeScore = parseInt(payload.aptitudeScore);
    student.technicalScore = parseInt(payload.technicalScore);

    saveDemoData();
    showToast("Student updated.", "ok");
    closeModal("m-edit-student");
    updateDashboard(computeLocalStats());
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

  if (isDemoMode) {
    let updatedList = [];
    for (let i = 0; i < allStudents.length; i++) {
      if (allStudents[i].id !== id) {
        updatedList.push(allStudents[i]);
      }
    }
    allStudents = updatedList;
    saveDemoData();
    showToast("Student deleted.", "ok");
    updateDashboard(computeLocalStats());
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
    tbody.innerHTML = emptyRow(7, "No companies found. Add one to get started.");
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

    let counts = countCompanyEligibility(c);

    html +=
      "<tr>" +
      "<td><strong>" + escapeHtml(c.name) + "</strong><br><span class='sub-id'>" + escapeHtml(c.id) + "</span></td>" +
      "<td>" + makeBadge("Min " + formatNumber(c.minCgpa), "badge-blue") + "</td>" +
      "<td>" + makeBadge("Max " + c.maxBacklogs, "badge-gray") + "</td>" +
      "<td>" + branchesHtml + "</td>" +
      "<td>" + makeBadge(counts.eligible + " Eligible", "badge-green") + "</td>" +
      "<td>" + makeBadge(counts.ineligible + " Ineligible", "badge-red") + "</td>" +
      "<td><button class='btn btn-danger btn-sm' onclick=\"deleteCompany('" + escapeHtml(c.id) + "')\">Delete</button></td>" +
      "</tr>";
  }

  tbody.innerHTML = html;
}

function validateCompanyPayload(payload) {
  if (!payload.id || !payload.name) {
    return "Company ID and Name are required.";
  }
  let minCgpa = parseFloat(payload.minCgpa);
  if (isNaN(minCgpa) || minCgpa < 0 || minCgpa > 10) {
    return "Minimum CGPA must be between 0 and 10.";
  }
  let maxBl = parseInt(payload.maxBacklogs);
  if (isNaN(maxBl) || maxBl < 0) {
    return "Max Backlogs cannot be negative.";
  }
  return null;
}

async function addCompany() {
  let payload = {
    id: getValue("ac-id").toUpperCase(),
    name: getValue("ac-name"),
    minCgpa: getValue("ac-cgpa") || "0",
    maxBacklogs: getValue("ac-bl") || "0",
    branches: getValue("ac-br")
  };

  let validationError = validateCompanyPayload(payload);
  if (validationError) {
    showToast(validationError, "err");
    return;
  }

  if (isDemoMode) {
    if (findById(allCompanies, payload.id)) {
      showToast("Company ID already exists.", "err");
      return;
    }

    let branchList = [];
    if (payload.branches) {
      let parts = payload.branches.split(",");
      for (let i = 0; i < parts.length; i++) {
        let b = parts[i].trim().toUpperCase();
        if (b) {
          branchList.push(b);
        }
      }
    }

    let newCompany = {
      id: payload.id,
      name: payload.name,
      minCgpa: parseFloat(payload.minCgpa),
      maxBacklogs: parseInt(payload.maxBacklogs),
      branches: branchList
    };

    allCompanies.push(newCompany);
    saveDemoData();
    showToast("Company added successfully.", "ok");
    closeModal("m-add-company");
    clearFields(["ac-id", "ac-name", "ac-cgpa", "ac-br"]);
    setValue("ac-bl", "0");
    updateDashboard(computeLocalStats());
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

  if (isDemoMode) {
    let updatedList = [];
    for (let i = 0; i < allCompanies.length; i++) {
      if (allCompanies[i].id !== id) {
        updatedList.push(allCompanies[i]);
      }
    }
    allCompanies = updatedList;
    saveDemoData();
    showToast("Company deleted.", "ok");
    updateDashboard(computeLocalStats());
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

  let schCmpSelect = document.getElementById("sch-cmp-select");
  if (schCmpSelect) {
    let oldSchCmp = schCmpSelect.value;
    schCmpSelect.innerHTML = cmpHtml;
    if (oldSchCmp && findById(allCompanies, oldSchCmp)) {
      schCmpSelect.value = oldSchCmp;
    }
  }

  let schDateInput = document.getElementById("sch-date");
  if (schDateInput && !schDateInput.value) {
    schDateInput.value = new Date().toISOString().split("T")[0];
  }

  if (oldStu && findById(allStudents, oldStu)) {
    stuSelect.value = oldStu;
  }
  if (oldCmp && findById(allCompanies, oldCmp)) {
    cmpSelect.value = oldCmp;
  }

  if (allStudents.length > 0 && allCompanies.length > 0) {
    evaluateEligibility();
  } else {
    document.getElementById("elig-result-box").innerHTML = "<p class='muted-text'>Add at least one student and one company to check eligibility.</p>";
    document.getElementById("elig-tbody").innerHTML = emptyRow(5, "No eligible candidates found.");
    setText("elig-count-badge", "0 candidates");
  }
}

function checkStudentEligible(student, company) {
  let sCgpa = parseFloat(student.cgpa) || 0;
  let cCgpa = parseFloat(company.minCgpa) || 0;
  let sBacklogs = parseInt(student.backlogs) || 0;
  let cBacklogs = parseInt(company.maxBacklogs) || 0;

  let cgpaPass = sCgpa >= cCgpa;
  let backlogPass = sBacklogs <= cBacklogs;
  let branchPass = false;

  if (!company.branches || company.branches.length === 0) {
    branchPass = true;
  } else {
    let stuBranch = String(student.branch || "").trim().toUpperCase();
    for (let i = 0; i < company.branches.length; i++) {
      if (String(company.branches[i]).trim().toUpperCase() === stuBranch) {
        branchPass = true;
        break;
      }
    }
  }

  return cgpaPass && backlogPass && branchPass;
}

async function evaluateEligibility() {
  let stuId = getValue("elig-stu-select");
  let cmpId = getValue("elig-cmp-select");

  let student = findById(allStudents, stuId);
  let company = findById(allCompanies, cmpId);

  if (!student || !company) {
    return;
  }

  let sCgpa = parseFloat(student.cgpa) || 0;
  let cCgpa = parseFloat(company.minCgpa) || 0;
  let sBacklogs = parseInt(student.backlogs) || 0;
  let cBacklogs = parseInt(company.maxBacklogs) || 0;

  let cgpaPass = sCgpa >= cCgpa;
  let backlogPass = sBacklogs <= cBacklogs;
  let branchPass = false;

  if (!company.branches || company.branches.length === 0) {
    branchPass = true;
  } else {
    let stuBranch = String(student.branch || "").trim().toUpperCase();
    for (let i = 0; i < company.branches.length; i++) {
      if (String(company.branches[i]).trim().toUpperCase() === stuBranch) {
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
    let reasons = [];
    if (!cgpaPass) {
      reasons.push("CGPA " + formatNumber(sCgpa) + " is below cutoff " + formatNumber(cCgpa));
    }
    if (!backlogPass) {
      reasons.push("Active backlogs (" + sBacklogs + ") exceed limit (" + cBacklogs + ")");
    }
    if (!branchPass) {
      reasons.push("Branch " + student.branch + " is not in allowed list (" + allowedText + ")");
    }

    resultHtml +=
      "<div class='verdict-box verdict-fail'>" +
      "Does Not Meet Criteria" +
      "<div class='verdict-reason'>" + escapeHtml(reasons.join("; ")) + "</div>" +
      "</div>";
  }

  document.getElementById("elig-result-box").innerHTML = resultHtml;
  setText("elig-cmp-title", "Shortlisted for " + company.name);

  let eligibleList = [];
  if (isDemoMode) {
    for (let i = 0; i < allStudents.length; i++) {
      if (checkStudentEligible(allStudents[i], company)) {
        eligibleList.push(allStudents[i]);
      }
    }
  } else {
    let response = await fetch(API_URL + "/eligible?companyId=" + encodeURIComponent(company.id));
    eligibleList = await response.json();
  }

  let ineligibleCount = allStudents.length - eligibleList.length;
  setText("elig-count-badge", eligibleList.length + " eligible · " + ineligibleCount + " ineligible");

  let tbody = document.getElementById("elig-tbody");
  if (eligibleList.length === 0) {
    tbody.innerHTML = emptyRow(5, "No eligible candidates found for this company.");
    return;
  }

  eligibleList = rankStudentsByCgpa(eligibleList);

  let rowsHtml = "";
  for (let i = 0; i < eligibleList.length; i++) {
    let x = eligibleList[i];
    let blBadge = parseInt(x.backlogs) === 0 ? makeBadge("Clean", "badge-green") : makeBadge(x.backlogs, "badge-red");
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
const INTERVIEW_VENUES = [
  "Interview Room A",
  "Interview Room B",
  "Placement Boardroom C",
  "Conference Lab 1"
];

const INTERVIEW_TIMINGS = [
  "09:30 AM - 10:30 AM",
  "10:45 AM - 11:45 AM",
  "12:00 PM - 01:00 PM",
  "02:00 PM - 03:00 PM",
  "03:15 PM - 04:15 PM",
  "04:30 PM - 05:30 PM"
];

function normalizeText(value) {
  return String(value || "").trim().toLowerCase();
}

function hasSlotClash(room, timeSlot, date, studentId) {
  let targetDate = normalizeText(date);
  let targetTime = normalizeText(timeSlot);
  let targetRoom = normalizeText(room);
  let targetStudent = normalizeText(studentId);

  for (let i = 0; i < allSlots.length; i++) {
    let existing = allSlots[i];
    if (normalizeText(existing.date) === targetDate && normalizeText(existing.timeSlot) === targetTime) {
      if (normalizeText(existing.room) === targetRoom) {
        return true;
      }
      if (normalizeText(existing.studentId) === targetStudent) {
        return true;
      }
    }
  }
  return false;
}

function alreadyScheduledForDrive(studentId, companyName, roundName) {
  let targetStudent = normalizeText(studentId);
  let targetCompany = normalizeText(companyName);
  let targetRound = normalizeText(roundName);

  for (let i = 0; i < allSlots.length; i++) {
    let s = allSlots[i];
    if (
      normalizeText(s.studentId) === targetStudent &&
      normalizeText(s.companyName) === targetCompany &&
      normalizeText(s.roundName) === targetRound
    ) {
      return true;
    }
  }
  return false;
}

function hasPassedRound1(studentId, companyName) {
  let targetStudent = normalizeText(studentId);
  let targetCompany = normalizeText(companyName);

  for (let i = 0; i < allSlots.length; i++) {
    let s = allSlots[i];
    if (
      normalizeText(s.studentId) === targetStudent &&
      normalizeText(s.companyName) === targetCompany &&
      normalizeText(s.roundName) === "round 1" &&
      s.passed === true
    ) {
      return true;
    }
  }
  return false;
}

function getNextSlotNumber() {
  let maxNum = 0;
  for (let i = 0; i < allSlots.length; i++) {
    let parts = String(allSlots[i].slotId || "").split("-");
    let num = parseInt(parts[parts.length - 1]);
    if (!isNaN(num) && num > maxNum) {
      maxNum = num;
    }
  }
  return maxNum + 1;
}

async function toggleSlotPass(slotId) {
  let targetSlot = null;
  for (let i = 0; i < allSlots.length; i++) {
    if (allSlots[i].slotId === slotId) {
      targetSlot = allSlots[i];
      break;
    }
  }
  if (!targetSlot) {
    return;
  }

  let nextPassed = !targetSlot.passed;

  if (!isDemoMode) {
    try {
      let response = await fetch(API_URL + "/slots/" + encodeURIComponent(slotId) + "/result", {
        method: "PUT",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ passed: nextPassed })
      });
      let data = await response.json();
      if (!response.ok) {
        showToast(data.message || "Could not update interview result.", "err");
        return;
      }
      targetSlot.passed = nextPassed;
      showToast(data.message, nextPassed ? "ok" : "info");
      loadAllData();
      return;
    } catch (err) {
      showToast("Cannot reach server. Make sure Java Main is running on port 8080.", "err");
      return;
    }
  }

  targetSlot.passed = nextPassed;
  saveDemoData();
  renderSlotsTable();
  if (targetSlot.passed) {
    showToast(targetSlot.studentName + " marked Passed in Round 1.", "ok");
  } else {
    showToast(targetSlot.studentName + " marked Pending in Round 1.", "info");
  }
}

async function autoScheduleSlots() {
  let companyId = getValue("sch-cmp-select");
  let roundName = getValue("sch-round") || "Round 1";
  let driveDate = getValue("sch-date") || new Date().toISOString().split("T")[0];

  if (normalizeText(roundName) === "all rounds") {
    showToast("Please select Round 1 or Round 2 to schedule.", "err");
    return;
  }

  let company = findById(allCompanies, companyId);
  if (!company) {
    showToast("Please add and select a company first.", "err");
    return;
  }

  if (!isDemoMode) {
    try {
      let response = await fetch(API_URL + "/slots/schedule", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({
          companyId: company.id,
          roundName: roundName,
          date: driveDate
        })
      });
      let data = await response.json();
      if (response.ok) {
        showToast(data.message, data.scheduledCount > 0 ? "ok" : "info");
        loadAllData();
      } else {
        showToast(data.message || "Scheduling failed.", "err");
      }
    } catch (err) {
      showToast("Cannot reach server. Make sure Java Main is running on port 8080.", "err");
    }
    return;
  }

  // Find all eligible students for the selected company
  let candidates = [];
  for (let i = 0; i < allStudents.length; i++) {
    let student = allStudents[i];
    if (!checkStudentEligible(student, company)) {
      continue;
    }
    if (normalizeText(roundName) === "round 2" && !hasPassedRound1(student.id, company.name)) {
      continue;
    }
    candidates.push(student);
  }

  if (candidates.length === 0) {
    if (normalizeText(roundName) === "round 2") {
      showToast("No students have passed Round 1 for " + company.name + " yet.", "err");
    } else {
      showToast("No eligible students found for " + company.name + ".", "err");
    }
    return;
  }

  // Sort candidates by highest CGPA first (tie-break by fewer backlogs)
  candidates.sort(function (a, b) {
    if (b.cgpa !== a.cgpa) {
      return b.cgpa - a.cgpa;
    }
    return a.backlogs - b.backlogs;
  });

  let assignedCount = 0;
  let venueIndex = 0;
  let timingIndex = 0;
  let totalCombinations = INTERVIEW_VENUES.length * INTERVIEW_TIMINGS.length;

  for (let i = 0; i < candidates.length; i++) {
    let student = candidates[i];
    if (alreadyScheduledForDrive(student.id, company.name, roundName)) {
      continue;
    }

    let slotFound = false;
    let checked = 0;

    while (!slotFound && checked < totalCombinations) {
      let room = INTERVIEW_VENUES[venueIndex];
      let time = INTERVIEW_TIMINGS[timingIndex];

      if (!hasSlotClash(room, time, driveDate, student.id)) {
        let newSlot = {
          slotId: "SLOT-" + getNextSlotNumber(),
          studentId: student.id,
          studentName: student.name,
          companyName: company.name,
          roundName: roundName,
          room: room,
          timeSlot: time,
          date: driveDate,
          passed: false
        };
        allSlots.push(newSlot);
        assignedCount = assignedCount + 1;
        slotFound = true;
      }

      venueIndex = venueIndex + 1;
      if (venueIndex >= INTERVIEW_VENUES.length) {
        venueIndex = 0;
        timingIndex = (timingIndex + 1) % INTERVIEW_TIMINGS.length;
      }
      checked = checked + 1;
    }
  }

  if (assignedCount === 0) {
    showToast("All eligible candidates already have slots for " + roundName + ".", "info");
    return;
  }

  if (isDemoMode) {
    saveDemoData();
  }

  showToast("Scheduled " + assignedCount + " clash-free " + roundName + " slot(s) for " + company.name + ".", "ok");
  updateDashboard(computeLocalStats());
}

function renderSlotsTable() {
  let totalCount = allSlots.length;
  setText("kpi-slots", totalCount);
  setText("nav-slot-count", totalCount);

  let selectedRound = getValue("sch-round") || "All Rounds";
  let filteredSlots = [];

  for (let i = 0; i < allSlots.length; i++) {
    if (normalizeText(selectedRound) === "all rounds") {
      filteredSlots.push(allSlots[i]);
    } else if (normalizeText(allSlots[i].roundName) === normalizeText(selectedRound)) {
      filteredSlots.push(allSlots[i]);
    }
  }

  setText("slot-count-badge", filteredSlots.length + " slots");

  let tbody = document.getElementById("slots-tbody");
  if (filteredSlots.length === 0) {
    tbody.innerHTML = emptyRow(8, "No interview slots scheduled for " + selectedRound + ".");
    return;
  }

  let html = "";
  for (let i = 0; i < filteredSlots.length; i++) {
    let slot = filteredSlots[i];
    let resultHtml = "<span class='badge badge-blue'>Scheduled</span>";

    if (normalizeText(slot.roundName) === "round 1") {
      if (slot.passed === true) {
        resultHtml = "<button class='btn btn-primary btn-sm' onclick=\"toggleSlotPass('" + escapeHtml(slot.slotId) + "')\">Passed</button>";
      } else {
        resultHtml = "<button class='btn btn-outline btn-sm' onclick=\"toggleSlotPass('" + escapeHtml(slot.slotId) + "')\">Mark Pass</button>";
      }
    }

    html +=
      "<tr>" +
      "<td><span class='sub-id'>" + escapeHtml(slot.slotId) + "</span></td>" +
      "<td><strong>" + escapeHtml(slot.studentName) + "</strong><br><span class='sub-id'>" + escapeHtml(slot.studentId) + "</span></td>" +
      "<td>" + escapeHtml(slot.companyName) + "</td>" +
      "<td>" + makeBadge(escapeHtml(slot.roundName), "badge-blue") + "</td>" +
      "<td>" + makeBadge(escapeHtml(slot.room), "badge-gray") + "</td>" +
      "<td>" + escapeHtml(slot.timeSlot) + "</td>" +
      "<td>" + escapeHtml(slot.date) + "</td>" +
      "<td>" + resultHtml + "</td>" +
      "</tr>";
  }

  tbody.innerHTML = html;
}

async function clearAllSlots() {
  if (!confirm("Clear ALL interview slots?")) {
    return;
  }

  if (isDemoMode) {
    allSlots = [];
    saveDemoData();
    showToast("All interview slots cleared.", "info");
    updateDashboard(computeLocalStats());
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
// 8. SEARCH, FILTERS, RANKING & REPORTS
// ==========================================
function toggleStudentRankSort() {
  sortStudentsByRank = !sortStudentsByRank;
  let btn = document.getElementById("rank-sort-btn");
  if (btn) {
    btn.textContent = sortStudentsByRank ? "Default Order" : "Rank by CGPA";
  }
  applyStudentFilters();
}

function viewRankedStudents() {
  sortStudentsByRank = true;
  let btn = document.getElementById("rank-sort-btn");
  if (btn) {
    btn.textContent = "Default Order";
  }
  showPage("students");
  applyStudentFilters();
}

function applyStudentFilters() {
  let topQuery = getValue("search-input").toLowerCase();
  let nameQuery = getValue("filter-name").toLowerCase();
  let branchFilter = getValue("filter-branch").toUpperCase();
  let minCgpaStr = getValue("filter-cgpa");
  let backlogFilter = getValue("filter-backlogs");

  let filtered = [];
  for (let i = 0; i < allStudents.length; i++) {
    let s = allStudents[i];
    let searchable = (s.id + " " + s.name + " " + s.branch + " " + s.email).toLowerCase();

    if (topQuery && searchable.indexOf(topQuery) === -1) {
      continue;
    }
    if (nameQuery && (s.id + " " + s.name).toLowerCase().indexOf(nameQuery) === -1) {
      continue;
    }
    if (branchFilter && String(s.branch || "").toUpperCase() !== branchFilter) {
      continue;
    }
    if (minCgpaStr !== "") {
      let minCgpa = parseFloat(minCgpaStr);
      if (!isNaN(minCgpa) && parseFloat(s.cgpa) < minCgpa) {
        continue;
      }
    }

    let bl = parseInt(s.backlogs) || 0;
    if (backlogFilter === "0" && bl !== 0) {
      continue;
    } else if (backlogFilter === "1" && bl > 1) {
      continue;
    } else if (backlogFilter === "2" && bl > 2) {
      continue;
    } else if (backlogFilter === "gt0" && bl <= 0) {
      continue;
    }

    filtered.push(s);
  }

  if (sortStudentsByRank) {
    filtered = rankStudentsByCgpa(filtered);
  }

  renderStudentsTable(filtered);
}

function resetStudentFilters() {
  setValue("filter-name", "");
  setValue("filter-branch", "");
  setValue("filter-cgpa", "");
  setValue("filter-backlogs", "");
  applyStudentFilters();
}

function searchRecords() {
  applyStudentFilters();

  let query = getValue("search-input").toLowerCase();
  if (!query) {
    renderCompaniesTable(allCompanies);
    return;
  }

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

function escapeCsvCell(value) {
  let text = String(value === null || value === undefined ? "" : value);
  if (text.indexOf(",") !== -1 || text.indexOf("\"") !== -1 || text.indexOf("\n") !== -1) {
    return "\"" + text.replace(/\"/g, "\"\"") + "\"";
  }
  return text;
}

function exportPlacementReport(format) {
  if (allStudents.length === 0 && allCompanies.length === 0) {
    showToast("Add students and companies before exporting a report.", "err");
    return;
  }

  let stats = computeLocalStats();
  let rankedStudents = rankStudentsByCgpa(allStudents);
  let output = "";

  if (format === "csv") {
    output += "Section,CompanyID,CompanyName,StudentID,StudentName,Branch,CGPA,Backlogs,EligibleCount,IneligibleCount,Notes\n";
    output += "SUMMARY,-,-,-,-,-,-,-," + stats.eligibleStudents + "," + stats.ineligibleStudents + ",TotalStudents=" + stats.totalStudents + ";TotalCompanies=" + stats.totalCompanies + "\n";

    for (let i = 0; i < allCompanies.length; i++) {
      let c = allCompanies[i];
      let counts = countCompanyEligibility(c);
      output += "COMPANY_STATS," + escapeCsvCell(c.id) + "," + escapeCsvCell(c.name) + ",-,-,-,-,-," + counts.eligible + "," + counts.ineligible + ",MinCGPA=" + formatNumber(c.minCgpa) + "\n";

      for (let j = 0; j < rankedStudents.length; j++) {
        let s = rankedStudents[j];
        if (checkStudentEligible(s, c)) {
          output += "ELIGIBLE_STUDENT," + escapeCsvCell(c.id) + "," + escapeCsvCell(c.name) + "," + escapeCsvCell(s.id) + "," + escapeCsvCell(s.name) + "," + escapeCsvCell(s.branch) + "," + formatNumber(s.cgpa) + "," + s.backlogs + "," + counts.eligible + "," + counts.ineligible + ",ELIGIBLE\n";
        }
      }
    }
    downloadTextFile("placement_report.csv", output, "text/csv");
    showToast("Exported placement_report.csv", "ok");
    return;
  }

  output += "============================================================\n";
  output += "           PLACEMENTHUB - PLACEMENT & ELIGIBILITY REPORT     \n";
  output += "============================================================\n";
  output += "Total Students      : " + stats.totalStudents + "\n";
  output += "Total Companies     : " + stats.totalCompanies + "\n";
  output += "Eligible Students   : " + stats.eligibleStudents + "\n";
  output += "Ineligible Students : " + stats.ineligibleStudents + "\n";
  output += "Interview Slots     : " + stats.totalSlots + "\n";
  output += "============================================================\n\n";

  output += "STUDENT RANKING (BY CGPA)\n";
  output += "------------------------------------------------------------\n";
  for (let i = 0; i < rankedStudents.length; i++) {
    let s = rankedStudents[i];
    output += "#" + (i + 1) + " | " + s.id + " | " + s.name + " | " + s.branch + " | CGPA: " + formatNumber(s.cgpa) + " | Backlogs: " + s.backlogs + "\n";
  }

  output += "\nCOMPANY-WISE ELIGIBLE STUDENTS & STATS\n";
  output += "------------------------------------------------------------\n";
  for (let i = 0; i < allCompanies.length; i++) {
    let c = allCompanies[i];
    let counts = countCompanyEligibility(c);
    output += "\nCompany: " + c.name + " (" + c.id + ") | Min CGPA: " + formatNumber(c.minCgpa) + " | Max Backlogs: " + c.maxBacklogs + "\n";
    output += "Eligible: " + counts.eligible + " | Ineligible: " + counts.ineligible + "\n";

    let found = 0;
    for (let j = 0; j < rankedStudents.length; j++) {
      let s = rankedStudents[j];
      if (checkStudentEligible(s, c)) {
        output += "  - " + s.id + " | " + s.name + " (" + s.branch + ") | CGPA: " + formatNumber(s.cgpa) + "\n";
        found = found + 1;
      }
    }
    if (found === 0) {
      output += "  (No eligible students)\n";
    }
  }

  downloadTextFile("placement_report.txt", output, "text/plain");
  showToast("Exported placement_report.txt", "ok");
}

function downloadTextFile(filename, content, mimeType) {
  if (typeof Blob === "undefined" || typeof URL === "undefined" || !URL.createObjectURL) {
    return;
  }
  let blob = new Blob([content], { type: mimeType });
  let url = URL.createObjectURL(blob);
  let link = document.createElement("a");
  link.href = url;
  link.download = filename;
  document.body.appendChild(link);
  link.click();
  document.body.removeChild(link);
  URL.revokeObjectURL(url);
}

function splitCsvRow(line) {
  let cells = [];
  let current = "";
  let inQuotes = false;

  for (let i = 0; i < line.length; i++) {
    let ch = line.charAt(i);
    if (ch === "\"") {
      inQuotes = !inQuotes;
    } else if (ch === "," && !inQuotes) {
      cells.push(current.trim());
      current = "";
    } else {
      current += ch;
    }
  }
  cells.push(current.trim());
  return cells;
}

async function importStudentCsv(input) {
  let file = input.files[0];
  if (!file) {
    return;
  }

  let csvText = await file.text();
  input.value = "";
  showToast("Importing students...", "info");

  if (isDemoMode) {
    let lines = csvText.split(/\r?\n/);
    if (lines.length < 2) {
      showToast("CSV is empty.", "err");
      return;
    }

    let headers = splitCsvRow(lines[0]);
    let col = {};
    for (let i = 0; i < headers.length; i++) {
      col[headers[i].toLowerCase()] = i;
    }

    if (col["studentid"] === undefined || col["name"] === undefined || col["branch"] === undefined) {
      showToast("CSV must include studentId, name, and branch columns.", "err");
      return;
    }

    let added = 0;
    let skipped = 0;

    for (let r = 1; r < lines.length; r++) {
      let line = lines[r].trim();
      if (!line) continue;

      let cells = splitCsvRow(line);
      let id = (cells[col["studentid"]] || "").trim().toUpperCase();
      let name = (cells[col["name"]] || "").trim();
      let branch = (cells[col["branch"]] || "").trim().toUpperCase();
      let email = col["email"] !== undefined && (cells[col["email"]] || "").trim()
        ? (cells[col["email"]] || "").trim()
        : id.toLowerCase() + "@placement.edu";
      let phone = col["phone"] !== undefined && (cells[col["phone"]] || "").trim()
        ? (cells[col["phone"]] || "").trim()
        : "0000000000";

      let candidate = {
        id: id,
        name: name,
        email: email,
        phone: phone,
        branch: branch,
        semester: cells[col["semester"]] || "",
        cgpa: cells[col["cgpa"]] || "",
        backlogs: cells[col["backlogs"]] || "0",
        aptitudeScore: col["aptitudescore"] !== undefined && cells[col["aptitudescore"]] !== "" ? cells[col["aptitudescore"]] : "0",
        technicalScore: col["technicalscore"] !== undefined && cells[col["technicalscore"]] !== "" ? cells[col["technicalscore"]] : "0"
      };

      if (findById(allStudents, id) || validateStudentPayload(candidate, true) !== null) {
        skipped = skipped + 1;
        continue;
      }

      allStudents.push({
        id: id,
        name: name,
        email: email,
        phone: phone,
        branch: branch,
        semester: parseInt(candidate.semester),
        cgpa: parseFloat(candidate.cgpa),
        backlogs: parseInt(candidate.backlogs),
        aptitudeScore: parseInt(candidate.aptitudeScore),
        technicalScore: parseInt(candidate.technicalScore)
      });
      added = added + 1;
    }

    saveDemoData();
    showToast("Imported " + added + " student(s). Skipped: " + skipped, "ok");
    updateDashboard(computeLocalStats());
    return;
  }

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

  if (isDemoMode) {
    let lines = csvText.split(/\r?\n/);
    if (lines.length < 2) {
      showToast("CSV is empty.", "err");
      return;
    }

    let headers = splitCsvRow(lines[0]);
    let col = {};
    for (let i = 0; i < headers.length; i++) {
      col[headers[i].toLowerCase()] = i;
    }

    if (col["companyid"] === undefined || col["companyname"] === undefined) {
      showToast("CSV must include companyId and companyName columns.", "err");
      return;
    }

    let added = 0;
    let skipped = 0;

    for (let r = 1; r < lines.length; r++) {
      let line = lines[r].trim();
      if (!line) continue;

      let cells = splitCsvRow(line);
      let id = (cells[col["companyid"]] || "").trim().toUpperCase();
      let name = (cells[col["companyname"]] || "").trim();
      let minCgpaStr = cells[col["mincgpa"]] || "";
      let maxBlStr = cells[col["maxbacklogs"]] || "0";

      let cmpCheck = {
        id: id,
        name: name,
        minCgpa: minCgpaStr,
        maxBacklogs: maxBlStr
      };

      if (findById(allCompanies, id) || validateCompanyPayload(cmpCheck) !== null) {
        skipped = skipped + 1;
        continue;
      }

      let branchText = col["eligiblebranches"] !== undefined ? cells[col["eligiblebranches"]] : "";
      let branchList = [];
      if (branchText) {
        let parts = branchText.split(",");
        for (let b = 0; b < parts.length; b++) {
          let trimmed = parts[b].trim().toUpperCase();
          if (trimmed) branchList.push(trimmed);
        }
      }

      allCompanies.push({
        id: id,
        name: name,
        minCgpa: parseFloat(minCgpaStr),
        maxBacklogs: parseInt(maxBlStr),
        branches: branchList
      });
      added = added + 1;
    }

    saveDemoData();
    showToast("Imported " + added + " company(ies). Skipped: " + skipped, "ok");
    updateDashboard(computeLocalStats());
    return;
  }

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

window.onload = loadAllData;
