const assert = require('node:assert/strict');
const { mkdtemp, readFile, rm } = require('node:fs/promises');
const { tmpdir } = require('node:os');
const { join, resolve, delimiter } = require('node:path');
const { spawn, execFileSync } = require('node:child_process');
const { setTimeout: delay } = require('node:timers/promises');
const { chromium } = require(process.env.BANKGUARD_PLAYWRIGHT || 'playwright');

const base = 'http://127.0.0.1:8080';
const root = resolve(__dirname, '..');
const password = 'Example-Local-Acceptance-Password';
const passwordNext = 'Example-Local-Changed-Password';
const java = process.env.JAVA_HOME ? join(process.env.JAVA_HOME, 'bin', 'java') : 'java';
const dependencies = process.env.BANKGUARD_RUNTIME_CP || join(root, 'target', 'dependency', '*');
const errors = [];

async function workspace(page, name, heading) {
  const response = await page.goto(base + '/workspace/' + name);
  assert.equal(response.status(), 200);
  await page.getByRole('heading', { name: heading, exact: true }).first().waitFor();
  assert.equal(await page.getByText('Workspace temporarily unavailable').count(), 0);
}

async function form(page, action, data, submit = null) {
  const form = page.locator('form[action="' + action + '"]').first();
  for (const [name, value] of Object.entries(data)) {
    const field = form.locator('[name="' + name + '"]');
    const tag = await field.evaluate(element => element.tagName);
    if (tag === 'SELECT') await field.selectOption(value);
    else if (typeof value === 'boolean') await field.setChecked(value);
    else await field.fill(value);
  }
  const button = submit ? form.getByRole('button', { name: submit, exact: true })
    : form.locator('button[type=submit], button:not([type])').first();
  await button.click();
  await page.waitForLoadState();
}

async function post(page, action, data, csrf) {
  const token = csrf ?? await page.locator('input[name=csrf]').first().inputValue();
  return page.request.post(base + '/actions/' + action, {
    form: { csrf: token, ...data }, maxRedirects: 0, headers: { Origin: base }
  });
}

async function mutate(page, action, data, expected) {
  const response = await post(page, action, data);
  assert.equal(response.status(), 303, await response.text());
  const target = response.headers().location;
  const feedback = new URL(target, base).searchParams.get('message');
  assert.match(feedback, expected);
  await page.goto(new URL(target, base).href);
}

async function signIn(page, username, secret = password) {
  await page.goto(base + '/login');
  await form(page, '/login', { username, password: secret });
  await page.getByRole('heading', { name: 'Welcome, ' + username }).waitFor();
}

async function newPage(browser, options) {
  const context = await browser.newContext(options);
  const page = await context.newPage();
  page.setDefaultTimeout(10000);
  page.on('pageerror', error => errors.push(error.message));
  page.on('console', entry => {
    if (entry.type() === 'error' && !entry.text().startsWith('Failed to load resource:')) {
      errors.push(entry.text());
    }
  });
  return page;
}

async function structuredSimulation(analyst, admin, reviewer, ops, cro) {
  await workspace(analyst, 'projects', 'My projects');
  await form(analyst, '/actions/project', {
    name: 'PCI DSS simulation', category: 'PCI DSS Gap Analysis', description: 'Fictional payment network'
  });
  const link = analyst.locator('section').filter({ has: analyst.getByRole('heading', { name: 'PCI DSS simulation', exact: true }) })
    .getByRole('link', { name: 'Open GRC workspace', exact: true }).last();
  await link.click();
  const project = new URL(analyst.url()).searchParams.get('id');
  assert.ok(project);
  const address = (tab, extra = '') => base + '/project?id=' + project + '&tab=' + tab + extra;
  assert.equal((await admin.request.get(address('finding'))).status(), 403);
  await analyst.goto(address('simulation'));
  await analyst.getByText(/UDB-SCP-004/).waitFor();
  const staged = [
    ['scope', 'SCP-001', 'Active', '', 'Scope the shared infrastructure and document the assessment boundary.'],
    ['evidence', 'UDB-SEG-005', 'Collected', '1', 'One material test exception reached an administrative port.'],
    ['risk', 'RISK-01', 'Open', '2', 'The payment processing impact justifies a high score.'],
    ['finding', 'UDB-PCI-001', 'Open', '2,3', 'Link the test evidence and document the outdated rule as root cause.'],
    ['remediation', 'UDB-REM-006', 'Planned', '4', 'Assign the IT owner and target date for removing the outdated rule.'],
    ['decision', 'UDB-REM-007', 'Escalated', '4,5', 'Escalate the missed deadline and unresolved exposure.'],
    ['decision', 'UDB-GOV-008', 'Documented', '4,5', 'Document the fictional conditional extension and monitoring requirements.'],
    ['evidence', 'EVIDENCE-REQ-01', 'Requested', '4,5,7', 'Request monitoring evidence and proof of temporary restrictions.'],
    ['assessment', 'RETEST-01', 'Inconclusive', '4,5,7,8', 'Independent verification must wait for implementation evidence and retest results.']
  ];
  for (let i = 0; i < staged.length; i++) {
    const [tab, reference, status, related, narrative] = staged[i];
    const opened = await analyst.goto(address(tab, '&new=yes'));
    assert.equal(opened.status(), 200);
    const data = { reference, title: 'Stage ' + (i + 1), status, related, narrative };
    if (tab === 'remediation') Object.assign(data, { owner: 'IT Operations', due: '2024-01-10' });
    if (tab === 'risk') Object.assign(data, { likelihood: '4', impact: '5', residualLikelihood: '2', residualImpact: '3' });
    if (tab === 'finding') {
      data.narrative += '\n' + 'Long-form assessment detail. '.repeat(150) + 'Narrative tail.';
      await analyst.getByText('Register-specific details', { exact: true }).click();
      data.detail_root_cause = 'An outdated firewall rule was left active.';
    }
    await form(analyst, '/project', data);
    await analyst.getByText('Saved.', { exact: true }).waitFor();
    await analyst.goto(address('simulation'));
    await form(analyst, '/project', { record: String(i + 1), response: narrative });
    await analyst.getByText((i + 1) + ' of 9 stages saved.', { exact: true }).waitFor();
  }
  await analyst.getByText(/Exercise complete/).waitFor();
  const token = await analyst.locator('form[action="/logout"] [name=csrf]').inputValue();
  const denied = await admin.request.post(base + '/project', { form: {
    id: project, tab: 'finding', record: '4', reference: 'UDB-PCI-001', title: 'Unauthorized edit',
    status: 'Open', narrative: 'attempt', csrf: await admin.locator('form[action="/logout"] [name=csrf]').inputValue()
  } });
  assert.equal(denied.status(), 403);
  const csrf = await analyst.request.post(base + '/project', { form: { id: project, tab: 'finding', csrf: token + 'x' } });
  assert.equal(csrf.status(), 403);
  await analyst.getByRole('button', { name: 'Sign out' }).click();
  await analyst.waitForURL('**/login');
  await signIn(analyst, 'case-analyst', passwordNext);
  await analyst.goto(address('simulation'));
  await analyst.getByText('9 of 9 stages saved.', { exact: true }).waitFor();
  await analyst.goto(address('finding', '&record=4'));
  await analyst.getByText(/Narrative tail/).first().waitFor();
  await analyst.getByRole('link', { name: /UDB-SEG-005/ }).waitFor();
  assert.equal(await analyst.locator('[name=detail_root_cause]').inputValue(), 'An outdated firewall rule was left active.');
  await analyst.goto(address('remediation'));
  await analyst.getByText(/Overdue/).waitFor();
  await analyst.goto(address('control', '&new=yes'));
  await form(analyst, '/project', { reference: 'CTRL-SEG-01', title: 'Payment segmentation control',
    status: 'Active', narrative: 'Limit network access to approved paths.', related: '3,9' });
  await analyst.getByText('Saved.', { exact: true }).waitFor();
  await analyst.goto(address('evidence', '&new=yes'));
  await form(analyst, '/project', { reference: 'IMPLEMENTED-01', title: 'Implementation evidence',
    status: 'Collected', narrative: 'Fictional change and retest evidence: the rule was removed and the tested paths were blocked.', related: '5' });
  await analyst.getByText('Saved.', { exact: true }).waitFor();
  await analyst.getByRole('link', { name: 'Evidence attachments', exact: true }).click();
  await analyst.locator('input[type=file]').setInputFiles({
    name: 'implementation.txt', mimeType: 'text/plain', buffer: Buffer.from('Retest evidence preserved.')
  });
  await analyst.getByRole('button', { name: 'Attach file', exact: true }).click();
  await analyst.getByRole('heading', { name: 'implementation.txt', exact: true }).waitFor();
  const fileLink = analyst.getByRole('link', { name: /Download attachment/ });
  const fileUrl = new URL(await fileLink.getAttribute('href'), base).href;
  assert.equal((await reviewer.request.get(fileUrl)).status(), 403);
  const evidenceFile = await analyst.request.get(fileUrl);
  assert.equal(await evidenceFile.text(), 'Retest evidence preserved.');
  await analyst.getByText('Record owner assessment', { exact: true }).click();
  await form(analyst, '/project-document', { verdict: 'Accepted', reason: 'Matches the simulation record.' }, 'Save assessment');
  await analyst.getByText('Matches the simulation record.', { exact: true }).waitFor();

  await analyst.goto(base + '/project-actions?context=' + project);
  await form(analyst, '/project-actions', { record: '5', assignee: 'case-operations', note: 'Implement the approved corrective action.' });
  await analyst.getByText('Implement the approved corrective action.', { exact: true }).waitFor();
  await ops.goto(base + '/project-actions');
  await ops.getByRole('heading', { name: 'Assigned remediation', exact: true }).waitFor();
  await form(ops, '/project-actions', { note: 'Applied change and collected evidence.' });
  await analyst.reload();
  await analyst.getByText('Applied change and collected evidence.', { exact: true }).waitFor();
  await analyst.goto(address('remediation', '&record=5'));
  await form(analyst, '/project', { status: 'Implemented' });
  await analyst.getByText('Saved.', { exact: true }).waitFor();

  const acceptanceUrl = base + '/project-risk-acceptance?id=' + project;
  await analyst.goto(acceptanceUrl);
  await form(analyst, '/project-risk-acceptance', { record: '3', approver: 'case-executive',
    reason: 'Residual risk assessed after compensating controls.' }, 'Request acceptance');
  await analyst.getByRole('heading', { name: /Risk 3 · Pending/ }).waitFor();
  assert.equal((await reviewer.request.get(base + '/project-risk-acceptance')).status(), 403);
  await cro.goto(base + '/project-risk-acceptance');
  await form(cro, '/project-risk-acceptance', { outcome: 'Accepted', reason: 'Accept the residual exposure.',
    conditions: 'Monitor exceptions and escalate changes.', reviewOn: new Date(Date.now() + 30 * 86400000).toISOString().slice(0,10) }, 'Submit decision');
  await cro.getByRole('heading', { name: /Risk 3 · Accepted/ }).waitFor();
  await analyst.goto(acceptanceUrl);
  await analyst.getByText('Monitor exceptions and escalate changes.', { exact: true }).waitFor();

  const reviewUrl = base + '/project-review?id=' + project;
  assert.equal((await admin.request.get(reviewUrl)).status(), 403);
  assert.equal((await admin.request.get(base + '/project-review')).status(), 403);
  assert.equal((await reviewer.request.get(address('finding', '&record=4'))).status(), 403);
  await analyst.goto(reviewUrl);
  const reviewToken = await analyst.locator('form[action="/logout"] [name=csrf]').inputValue();
  const premature = await analyst.request.post(base + '/project-review', { form: {
    id: project, operation: 'close', record: '4', reason: 'Attempt before review', csrf: reviewToken
  } });
  assert.equal(premature.status(), 400);
  assert.match(await premature.text(), /current independent verification/);
  await form(analyst, '/project-review', { record: '4', reviewer: 'case-reviewer' }, 'Request review');
  await analyst.getByText('Review action saved.', { exact: true }).waitFor();
  await reviewer.goto(base + '/project-review');
  await reviewer.getByText('Review package', { exact: true }).click();
  await reviewer.getByText(/IMPLEMENTED-01/).first().waitFor();
  const delegated=reviewer.getByRole('link', { name: /Download review attachment: implementation.txt/ });
  const delegatedUrl=new URL(await delegated.getAttribute('href'),base).href;
  assert.equal(await (await reviewer.request.get(delegatedUrl)).text(),'Retest evidence preserved.');
  assert.equal((await admin.request.get(delegatedUrl)).status(),403);
  await form(reviewer, '/project-review', { outcome: 'Verified', reason: 'Implementation evidence confirms the retest and corrective action.' }, 'Submit review');
  await reviewer.getByText('Review action saved.', { exact: true }).waitFor();
  assert.equal((await reviewer.request.get(delegatedUrl)).status(),403);
  await analyst.goto(reviewUrl);
  await analyst.getByText('Close a verified finding', { exact: true }).click();
  const closure = analyst.locator('form').filter({ has: analyst.getByRole('button', { name: 'Close finding', exact: true }) });
  await closure.locator('[name=record]').fill('4');
  await closure.locator('[name=reason]').fill('Close after independent verification.');
  await closure.getByRole('button', { name: 'Close finding', exact: true }).click();
  await analyst.getByText('Review action saved.', { exact: true }).waitFor();
  await analyst.goto(address('finding', '&record=4'));
  await analyst.getByText(/Closed ·/).waitFor();
  const csvUrl = base + '/exports/register.csv?id=' + project + '&kind=finding';
  const csv = await analyst.request.get(csvUrl);
  assert.equal(csv.status(), 200);
  assert.match(await csv.text(), /UDB-PCI-001.*Closed/);
  assert.equal((await reviewer.request.get(csvUrl)).status(), 403);
  await workspace(analyst, 'overview', 'Welcome, case-analyst');
  await analyst.getByRole('heading', { name: 'Private project activity' }).waitFor();
  await workspace(analyst, 'projects', 'My projects');
  const projectPanel = analyst.locator('section#project-' + project);
  await projectPanel.getByText('Project details', { exact: true }).click();
  const update = projectPanel.locator('form[action="/actions/project-update"]');
  await update.locator('[name=status]').selectOption('Completed');
  await update.locator('[name=portfolio]').check();
  await update.getByRole('button', { name: 'Save project', exact: true }).click();
  await workspace(analyst, 'portfolio', 'My portfolio');
  await analyst.getByRole('heading', { name: 'PCI DSS simulation', exact: true }).waitFor();
  await analyst.goto(address('reports'));
  const downloaded = analyst.waitForEvent('download');
  await analyst.getByRole('link', { name: 'Download branded project report' }).click();
  const report = await downloaded;
  const bytes = await readFile(await report.path());
  assert.ok(bytes.includes(await readFile(join(root, 'src/main/resources/web/bankguard-brand.jpg'))));
  if (process.env.BANKGUARD_PDFTOTEXT) {
    const extracted = execFileSync(process.env.BANKGUARD_PDFTOTEXT, [await report.path(), '-'], { encoding: 'utf8' });
    assert.match(extracted, /UDB-GOV-008/);
    assert.match(extracted, /INDEPENDENT REVIEW/);
    assert.match(extracted, /PROJECT RISK ACCEPTANCE/);
    assert.match(extracted, /Narrative tail/);
    assert.match(extracted, /An outdated firewall rule was left active/);
    assert.ok(extracted.split('\f').length > 2, 'Structured report spans multiple pages');
  }
  await analyst.getByRole('button', { name: 'Sign out' }).click();
  await analyst.waitForURL('**/login');
  await signIn(analyst, 'case-analyst', passwordNext);
  await workspace(analyst, 'portfolio', 'My portfolio');
  await analyst.getByRole('heading', { name: 'PCI DSS simulation', exact: true }).waitFor();
  await analyst.goto(address('finding', '&record=4'));
  await analyst.getByText(/Closed ·/).waitFor();
  await analyst.goto(address('simulation'));
  await analyst.getByText('9 of 9 stages saved.', { exact: true }).waitFor();
  await analyst.goto(address('reports'));
  await analyst.getByRole('link', { name: 'Report snapshots', exact: true }).click();
  await form(analyst, '/project-document', {}, 'Save PDF snapshot');
  const snapshotLink = analyst.getByRole('link', { name: /Download snapshot/ });
  await snapshotLink.waitFor();
  const snapshotUrl = new URL(await snapshotLink.getAttribute('href'), base).href;
  const snapshot = await analyst.request.get(snapshotUrl);
  assert.equal(snapshot.status(), 200);
  assert.equal((await snapshot.body()).subarray(0,5).toString(), '%PDF-');
  assert.equal((await admin.request.get(snapshotUrl)).status(), 403);
  await analyst.goto(base + '/project-lifecycle?id=' + project);
  await form(analyst, '/project-lifecycle', { reason: 'File the completed case.' }, 'Archive project');
  await analyst.getByText(/Archived. Records and downloads/).waitFor();
  const ownerToken = await analyst.locator('form[action="/logout"] [name=csrf]').inputValue();
  const deniedEdit = await analyst.request.post(base + '/project', { form: {
    id: project, tab: 'scope', reference: 'ARCH-1', title: 'Denied', narrative: 'Archived',
    status: 'Active', csrf: ownerToken
  } });
  assert.equal(deniedEdit.status(), 400);
  assert.match(await deniedEdit.text(), /Restore this archived project/);
  assert.deepEqual(await (await analyst.request.get(snapshotUrl)).body(), await snapshot.body());
  await form(analyst, '/project-lifecycle', { reason: 'Reopen workspace for acceptance testing.' }, 'Restore project');
  await analyst.getByRole('button', { name: 'Archive project', exact: true }).waitFor();
  console.log('Structured PCI DSS simulation, verified closure, CSV, PDF, portfolio and owner isolation passed');
}

async function additionalScenarios(analyst) {
  const scenarios = [
    ['UDB-IT-001-v1', [['risk','Open'],['assessment','Inconclusive'],['decision','Documented']]],
    ['UDB-CTL-001-v1', [['control','Active'],['assessment','Ineffective'],['finding','Open']]],
    ['UDB-TPR-001-v1', [['scope','Active'],['evidence','Collected'],['risk','Open']]],
    ['UDB-AI-001-v1', [['risk','Open'],['assessment','Inconclusive'],['decision','Documented']]],
    ['UDB-BA-001-v1', [['scope','Active'],['control','Active'],['assessment','Inconclusive']]]
  ];
  for (const [key, stages] of scenarios) {
    await workspace(analyst, 'projects', 'My projects');
    await form(analyst, '/actions/project', { name: key, category: 'IT Risk Assessment', description: 'Fictional learning exercise' });
    await analyst.locator('section.project-panel').filter({
      has: analyst.getByRole('heading', { name: key, exact: true })
    }).getByRole('link', { name: 'Open GRC workspace' }).click();
    const id = new URL(analyst.url()).searchParams.get('id');
    const screen = (tab, extra = '') => base + '/project?id=' + id + '&tab=' + tab + extra;
    await analyst.goto(screen('simulation'));
    await form(analyst, '/project?choose=yes', { scenario: key }, 'Choose scenario');
    for (const [step, [kind, status]] of stages.entries()) {
      await analyst.goto(screen(kind,'&new=yes'));
      await form(analyst, '/project', { reference: 'STAGE-' + step, title: 'Stage ' + (step + 1),
        narrative: 'Documented fictional assessment and supporting observations.', status,
        related: step ? String(step) : '' });
      await analyst.getByText('Saved.', { exact: true }).waitFor();
      await analyst.goto(screen('simulation'));
      await form(analyst, '/project', { record: String(step + 1),
        response: 'Reviewed linked evidence and documented the rationale and remaining uncertainty.' });
      await analyst.getByText((step + 1) + ' of 3 stages saved.', { exact: true }).waitFor();
    }
    await analyst.getByText(/Exercise complete/).waitFor();
  }
  console.log('All six simulation categories passed browser acceptance');
}

async function specialisedRegisters(analyst, admin) {
  await workspace(analyst, 'projects', 'My projects');
  await form(analyst, '/actions/project', { name: 'Domain register exercise', category: 'IT Risk Assessment', description: 'Fictional domains' });
  await analyst.locator('section.project-panel').filter({
    has: analyst.getByRole('heading', { name: 'Domain register exercise', exact: true })
  }).getByRole('link', { name: 'Open GRC workspace' }).click();
  const id=new URL(analyst.url()).searchParams.get('id');
  const address=(kind,suffix='') => base+'/project?id='+id+'&tab='+kind+suffix;
  const rows=[
    ['vendor','VENDOR-01','Monitoring','Fictional payment processor',''],
    ['ai','AI-01','Assessment','Fictional fraud model','1'],
    ['objective','OBJ-01','Active','Improve closure controls',''],
    ['requirement','REQ-01','Approved','Require independent sign-off','3'],
    ['change','CHG-01','Implemented','Implement sign-off workflow','4'],
    ['uat','TEST-01','Accepted','Check sign-off and rejection paths','4']
  ];
  for (const [kind,reference,status,title,related] of rows) {
    await analyst.goto(address(kind,'&new=yes'));
    await form(analyst,'/project',{reference,status,title,related,narrative:'Fictional project work.'});
    await analyst.getByText('Saved.',{exact:true}).waitFor();
  }
  await analyst.goto(address('trace'));
  for (const reference of ['REQ-01','OBJ-01','CHG-01','TEST-01']) {
    await analyst.getByRole('link',{name:reference,exact:true}).waitFor();
  }
  await analyst.goto(address('vendor','&record=1'));
  await form(analyst,'/project',{status:'Offboarded', narrative:'Contract ended; access removal recorded.'});
  await analyst.getByText('Saved.',{exact:true}).waitFor();
  await analyst.goto(address('ai','&record=2'));
  await form(analyst,'/project',{status:'Retired', narrative:'Fraud model decommissioned after monitoring.'});
  await analyst.getByText('Saved.',{exact:true}).waitFor();
  assert.equal((await admin.request.get(address('vendor'))).status(),403);
  const csv=await analyst.request.get(base+'/exports/register.csv?id='+id+'&kind=ai');
  assert.match(await csv.text(),/Fictional fraud model/);
  assert.equal((await admin.request.get(base+'/exports/register.csv?id='+id+'&kind=ai')).status(),403);
  console.log('Vendor, AI, Business Analysis trace matrix and register isolation passed');
}

async function run() {
  const directory = await mkdtemp(join(tmpdir(), 'bankguard-browser-'));
  const database = join(directory, 'acceptance.db');
  let server;
  let browser;
  async function startServer() {
    server = spawn(java, ['-Dbankguard.db.url=jdbc:sqlite:' + database, '-cp',
      join(root, 'target', 'classes') + delimiter + dependencies, 'com.bankguard.web.WebApp'],
    { cwd: root, stdio: ['ignore', 'pipe', 'pipe'] });
    let output = '';
    server.on('error', error => { output += error.message; });
    server.stdout.on('data', data => { output += data; });
    server.stderr.on('data', data => { output += data; });
    for (let attempt = 0; !output.includes('is running at') && attempt < 120; attempt++) {
      if (server.exitCode !== null) break;
      await delay(100);
    }
    assert.match(output, /is running at/, output);
  }
  async function stopServer() {
    if (!server || server.exitCode !== null || server.signalCode !== null) return;
    await new Promise(done => {
      server.once('exit', done);
      server.kill();
    });
  }
  try {
    await startServer();
    browser = await chromium.launch({
      executablePath: process.env.BANKGUARD_CHROMIUM || undefined
    });
    const admin = await newPage(browser);
    await admin.goto(base);
    await admin.waitForURL('**/setup');
    await admin.getByRole('button', { name: 'Show password' }).first().click();
    assert.equal(await admin.locator('[name=password]').getAttribute('type'), 'text');
    await admin.getByRole('button', { name: 'Hide password' }).click();
    await form(admin, '/setup', { name: 'Local Admin', username: 'local-admin', password, confirm: 'Wrong-Confirmation' });
    assert.match(await admin.getByRole('alert').innerText(), /Passwords do not match/);
    await form(admin, '/setup', { name: 'Local Admin', username: 'local-admin', password, confirm: password });
    await admin.waitForURL('**/login');
    assert.equal((await admin.request.post(base + '/setup', { maxRedirects: 0 })).headers().location, '/login');
    await admin.goto(base + '/login');
    await form(admin, '/login', { username: 'local-admin', password: 'Invalid-Password' });
    assert.match(await admin.getByRole('alert').innerText(), /Sign-in failed/);
    await signIn(admin, 'local-admin');
    assert.equal((await admin.request.get(base + '/workspace/cro')).status(), 403);
    assert.equal((await admin.request.get(base + '/workspace/risks')).status(), 403);
    await workspace(admin, 'people', 'People & access');
    await workspace(admin, 'audit', 'Security events');

    console.log('Browser onboarding passed');
    const staff = [
      ['Case Analyst', 'case-analyst', 'RISK_ANALYST'],
      ['Case Operations', 'case-operations', 'IT_OPERATIONS_MANAGER'],
      ['Case Reviewer', 'case-reviewer', 'INDEPENDENT_REVIEWER'],
      ['Case Executive', 'case-executive', 'CRO'],
      ['Case Auditor', 'case-auditor', 'INTERNAL_AUDITOR']
    ];
    for (const [name, username, role] of staff) {
      await mutate(admin, 'employee', { name, username, role, password }, /created successfully/);
    }

    const analyst = await newPage(browser);
    await signIn(analyst, 'case-analyst');
    assert.equal((await analyst.request.get(base + '/workspace/cro')).status(), 403);
    assert.equal((await analyst.request.get(base + '/workspace/people')).status(), 403);
    assert.equal((await post(analyst, 'project', { name: 'Rejected' }, 'invalid')).status(), 403);
    await workspace(analyst, 'projects', 'My projects');
    await form(analyst, '/actions/project', {
      name: 'Private assessment', description: 'Review recovery controls.', category: 'IT Risk Assessment'
    });
    await analyst.getByRole('heading', { name: 'Private assessment' }).waitFor();
    await analyst.getByText('Tasks', { exact: true }).click();
    await form(analyst, '/actions/task', { name: 'Review procedure', description: 'Document evidence.' });
    await analyst.getByText('Tasks', { exact: true }).click();
    await form(analyst, '/actions/task-status', { status: 'Completed' });
    await analyst.getByText('100% of tasks complete', { exact: false }).waitFor();
    await analyst.getByText('Guided assignment', { exact: true }).click();
    await analyst.getByRole('link', { name: 'IT risk assessment', exact: true }).click();
    const answers = {
      answer0: 'A customer could lose access after weak sign-in checks allow a suspicious device.',
      answer1: 'Likelihood is 3 and impact is 5 because the simulated tests show two gaps.',
      answer2: 'The control owner should tune detection. Residual risk remains for unusual devices.'
    };
    await form(analyst, '/actions/assignment', answers, 'Save draft');
    await analyst.getByText('Guided assignment', { exact: true }).click();
    assert.equal(await analyst.locator('[name=answer0]').inputValue(), answers.answer0);
    await form(analyst, '/actions/assignment', answers, 'Submit assignment');
    await analyst.getByText('Project details', { exact: true }).click();
    await form(analyst, '/actions/project-update', {
      status: 'Completed', objectives: 'Document independent review',
      findings: 'Test of recovery safeguards', evidence: 'SIMULATED-RECORD-001',
      notes: 'Completed the learning case', recommendations: 'Review monthly.',
      outcome: 'A stronger process was proposed.', skills: 'Risk assessment', portfolio: true
    });
    await workspace(analyst, 'portfolio', 'My portfolio');
    await analyst.getByRole('heading', { name: 'Private assessment' }).waitFor();
    const download = analyst.waitForEvent('download');
    await analyst.getByRole('link', { name: 'Download PDF' }).click();
    const pdf = await download;
    assert.equal(pdf.suggestedFilename(), 'BankGuard-Project-1.pdf');
    const report = await readFile(await pdf.path());
    const logo = await readFile(join(root, 'src/main/resources/web/bankguard-brand.jpg'));
    assert.ok(report.includes(logo), 'The downloaded PDF embeds the original BankGuard JPEG');
    assert.equal(report.subarray(0, 5).toString(), '%PDF-');
    assert.match(report.toString('latin1'), /SIMULATED-RECORD-001/);
    assert.match(report.toString('latin1'), /\/Logo/);
    if (process.env.BANKGUARD_PDFTOTEXT) {
      const extracted = execFileSync(process.env.BANKGUARD_PDFTOTEXT, [await pdf.path(), '-'], { encoding: 'utf8' });
      assert.match(extracted, /SIMULATED-RECORD-001/);
      assert.match(extracted, /1 \/ [0-9]+/);
    }
    assert.equal((await admin.request.get(base + '/exports/project.pdf?id=1')).status(), 404);
    await workspace(admin, 'projects', 'My projects');
    assert.equal(await admin.getByText('Private assessment', { exact: true }).count(), 0);
    await mutate(admin, 'task', { project: '1', name: 'Unauthorised task' }, /Project not found/);
    await workspace(analyst, 'projects', 'My projects');
    await analyst.getByText('Share project summary', { exact: true }).click();
    await form(analyst, '/actions/project-share', { username: 'local-admin' });
    await workspace(admin, 'projects', 'My projects');
    await admin.getByRole('heading', { name: 'Private assessment' }).waitFor();
    assert.equal((await admin.request.get(base + '/exports/project.pdf?id=1')).status(), 404);
    await analyst.getByText('Share project summary', { exact: true }).click();
    await form(analyst, '/actions/project-unshare', {});
    await workspace(admin, 'projects', 'My projects');
    assert.equal(await admin.getByRole('heading', { name: 'Private assessment' }).count(), 0);
    await workspace(analyst, 'projects', 'My projects');
    await analyst.getByText('Project details', { exact: true }).click();
    await form(analyst, '/actions/project-update', { status: 'In Progress' });
    await workspace(analyst, 'portfolio', 'My portfolio');
    assert.equal(await analyst.getByRole('heading', { name: 'Private assessment' }).count(), 0);


    console.log('Private project, PDF and portfolio passed');
    const ops = await newPage(browser);
    const reviewer = await newPage(browser);
    const cro = await newPage(browser);
    const auditor = await newPage(browser, { viewport: { width: 390, height: 844 }, reducedMotion: 'reduce' });
    await signIn(ops, 'case-operations');
    await signIn(reviewer, 'case-reviewer');
    await signIn(cro, 'case-executive');
    await signIn(auditor, 'case-auditor');
    await workspace(cro, 'cro', 'CRO dashboard');
    await cro.getByText('No high-priority findings.').waitFor();
    assert.equal((await cro.request.get(base + '/workspace/people')).status(), 403);
    await workspace(auditor, 'audit', 'Audit history');
    assert.equal(await auditor.evaluate(() => matchMedia('(prefers-reduced-motion: reduce)').matches), true);
    await auditor.keyboard.press('Tab');
    assert.notEqual(await auditor.evaluate(() => document.activeElement.tagName), 'BODY');
    await auditor.getByRole('button', { name: 'Open navigation' }).click();
    await auditor.getByRole('link', { name: 'Risk register', exact: true }).click();

    const due = new Date(Date.now() + 14 * 86400000).toISOString().slice(0, 10);
    await workspace(analyst, 'risks', 'Risk register');
    await analyst.locator('[data-open=create-modal]').click();
    await form(analyst, '/actions/risk', {
      title: 'Recovery process risk', description: 'Weak account recovery checks affect customers',
      likelihood: '3', impact: '5', owner: '1'
    });
    await analyst.getByRole('cell', { name: 'Recovery process risk' }).waitFor();
    await mutate(analyst, 'control', { risk: '1', name: 'Recovery identity check', objective: 'Verify identity',
      type: 'Preventive', owner: '1', frequency: 'Every recovery request' }, /registered successfully/);
    await mutate(analyst, 'assessment', { control: '1', procedure: 'Check four recovery scenarios',
      period: 'November 2026', results: 'Three passed and one failed.', conclusion: 'Ineffective' }, /recorded successfully/);
    const review = { test: '1', decision: 'Approved', evidence: 'Four simulated tests', notes: 'Independent assessment review' };
    await mutate(reviewer, 'review', review, /rejected|requires|must|cannot/i);
    await mutate(analyst, 'evidence', { test: '1', name: 'Test evidence', source: 'Simulation',
      description: 'Recorded observations from four fictional trials', reference: 'SIM-TEST-1' }, /registered successfully/);
    await mutate(reviewer, 'review', review, /Decision: Approved/);
    await mutate(analyst, 'finding', { test: '1', title: 'Recovery verification gap', description: 'A fictional recovery failed.',
      severity: 'High', owner: '1', due }, /registered successfully/);
    await workspace(cro, 'cro', 'CRO dashboard');
    await cro.getByText('Recovery verification gap', { exact: false }).waitFor();
    await mutate(cro, 'close', { finding: '1', notes: 'Attempted before remediation' }, /rejected/i);
    const adminEmployees = await admin.request.get(base + '/workspace/people');
    assert.equal(adminEmployees.status(), 200);
    const staffRow = (await adminEmployees.text()).match(/<tr[^>]*><td>(\d+)<\/td><td>Case Operations<\/td>/);
    assert.ok(staffRow, 'Operations employee ID is shown');
    await mutate(ops, 'remediation', { finding: '1', description: 'Require stronger evidence', assignee: staffRow[1], due },
      /registered successfully/);
    await mutate(ops, 'complete', { action: '1', reference: 'SIM-RETEST-1' }, /marked as completed/);
    await mutate(reviewer, 'verify', { finding: '1', decision: 'Verified', evidence: 'SIM-RETEST-1',
      notes: 'Independent simulated retest passed' }, /Decision: Verified/);
    await mutate(cro, 'close', { finding: '1', notes: 'Independently verified recovery controls' }, /closed successfully/);
    await cro.getByRole('cell', { name: 'Closed', exact: true }).waitFor();
    await mutate(cro, 'risk-owner', { risk: '1', owner: staffRow[1] }, /updated successfully/);
    await workspace(cro, 'cro', 'CRO dashboard');
    await cro.getByRole('cell', { name: 'Case Operations', exact: true }).waitFor();
    await cro.getByRole('heading', { name: 'Monthly governance activity' }).waitFor();

    console.log('GRC workflow and role navigation passed');
    const analystRow = (await adminEmployees.text()).match(/<td>Case Analyst<\/td><td>(\d+)<\/td>/);
    assert.ok(analystRow, 'Analyst account ID is shown');
    await mutate(admin, 'assign-role', { account: analystRow[1], role: 'INTERNAL_AUDITOR' }, /assigned successfully/);
    await analyst.goto(base + '/workspace/projects');
    await analyst.waitForURL('**/login');
    await signIn(analyst, 'case-analyst');
    await workspace(analyst, 'audit', 'Audit history');
    await mutate(admin, 'reset-password', { account: analystRow[1], password: passwordNext }, /reset successfully/);
    await analyst.goto(base + '/workspace/projects');
    await analyst.waitForURL('**/login');
    await signIn(analyst, 'case-analyst', passwordNext);
    await structuredSimulation(analyst, admin, reviewer, ops, cro);
    await additionalScenarios(analyst);
    await specialisedRegisters(analyst, admin);
    await analyst.getByRole('button', { name: 'Sign out' }).click();
    await analyst.waitForURL('**/login');
    await analyst.goto(base + '/showcase');
    assert.equal(await analyst.getByText('Private assessment', { exact: true }).count(), 0);
    await stopServer();
    await startServer();
    await signIn(analyst, 'case-analyst', passwordNext);
    await workspace(analyst, 'learning', 'Learning dashboard');
    assert.equal(await analyst.getByText('3 of 3 stages', { exact: true }).count(), 5);
    await analyst.getByText('9 of 9 stages', { exact: true }).waitFor();
    await analyst.getByRole('link',{name:'UDB-BA-001-v1',exact:true}).click();
    await form(analyst,'/project?reattempt=yes',{},'Start another attempt');
    await analyst.getByText('0 of 3 stages saved.',{exact:true}).waitFor();
    await analyst.getByText('Earlier simulation attempts',{exact:true}).waitFor();
    await analyst.getByText('Earlier simulation attempts',{exact:true}).click();
    await analyst.getByText(/Attempt .*UDB-BA-001-v1.*Stage 1/).waitFor();
    await workspace(analyst, 'portfolio', 'My portfolio');
    await analyst.getByRole('heading', { name: 'PCI DSS simulation', exact: true }).waitFor();
    console.log('Restart preserved learning and portfolio data');
    assert.deepEqual(errors, []);
    console.log('BankGuard Chromium acceptance passed: onboarding, projects, assignments, portfolio, PDF, role restrictions, GRC workflow, CRO reporting, session revocation, and mobile navigation.');
  } finally {
    if (browser) await browser.close();
    await stopServer();
    await rm(directory, { recursive: true, force: true });
  }
}

run().catch(error => { console.error(error); process.exitCode = 1; });
