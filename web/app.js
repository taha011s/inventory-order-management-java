'use strict';

const $ = selector => document.querySelector(selector);
const tabs = [...document.querySelectorAll('[role=tab]')];
const purchase = $('#purchase');
const fields = purchase.elements;
const currency = new Intl.NumberFormat('en-US', { style: 'currency', currency: 'USD' });
const money = value => currency.format(value);
let products = [];
let searchVersion = 0;

function message(node, text = '', error = false) {
  node.hidden = !text;
  node.classList.toggle('error', error);
  node.textContent = text;
}

function connection(online) {
  const node = $('#connection');
  node.className = online ? 'online' : 'offline';
  node.textContent = online ? 'Database connected' : 'Database offline';
}

async function api(path, method = 'GET', data) {
  let response;
  try {
    response = await fetch('/api/' + path, {
      method,
      headers: data ? { 'Content-Type': 'application/json' } : {},
      body: JSON.stringify(data)
    });
  } catch {
    connection(false);
    throw new Error('Connection lost. Refresh the ledger before retrying.');
  }
  const result = await response.json();
  if (response.ok || response.status >= 500) connection(response.ok);
  if (!response.ok) {
    const error = new Error(result.error);
    error.status = response.status;
    throw error;
  }
  return result;
}

function cell(row, content, style = '') {
  const td = row.insertCell();
  td.className = style;
  if (content instanceof Node) td.append(content);
  else td.textContent = content;
  const heading = row.closest('table').tHead.rows[0].cells[td.cellIndex];
  if (heading) td.dataset.label = heading.textContent;
  return td;
}

function placeholder(body, text) {
  body.replaceChildren();
  const td = cell(body.insertRow(), text, 'empty');
  td.colSpan = body.closest('table').tHead.rows[0].cells.length;
  td.removeAttribute('data-label');
}

function render(body, rows, draw, empty) {
  body.replaceChildren();
  if (!rows.length) placeholder(body, empty);
  for (const row of rows) draw(body.insertRow(), row);
}

// Line drawings use only local, fixed SVG paths. Product text stays in text nodes.
const drawings = {
  'SSD-NV-1T': 'M2 12h40v16H2z M5 16h7v8H5z M15 16h8v8h-8z M26 16h8v8h-8z M38 13v14m2-14v14',
  'RAM-D4-16': 'M2 11h40v15H24v-2h-3v2H2z M5 14h6v8H5z M14 14h6v8h-6z M23 14h6v8h-6z M32 14h6v8h-6z M4 28h15m7 0h14',
  'CAB-C-2M': 'M11 9h-4v8h7V9z M8 9V5h5v4 M10 17v8c0 10 12 10 12 0V14c0-9 12-9 12 0v6 M31 20h6v8h-6z M32 28v4h4v-4',
  'HUB-C-07': 'M3 16h37v13H3z M6 20h7v4H6z M16 20h7v4h-7z M26 20h6v4h-6z M36 21v2 M9 16V9q0-4 5-4h11 M25 3h8v5h-8z',
  'NET-SW-08': 'M2 16l5-7h30l5 7v12H2z M2 16h40 M6 20h5v5H6z M14 20h5v5h-5z M22 20h5v5h-5z M30 20h5v5h-5z M38 21v1',
  'CAB-CAT6-5': 'M11 12c-15 3-9 21 6 18s18-20 5-20S6 24 17 24s14-10 14-10 M6 4h9v9H6z M8 4v4m3-4v4 M29 6h9v9h-9z M31 6v4m3-4v4',
  'PSU-650-B': 'M5 11h25v23H5z M5 11l9-7h24v22l-8 8 M30 11l8-7 M17 14a8 8 0 1 0 .1 0 M17 18a4 4 0 1 0 .1 0 M33 14v11m2-13v11',
  'KBD-MECH': 'M5 10h34l4 18H1z M6 14h32M5 18h34M5 22h34M14 25h14 M10 12v10m5-10v10m5-10v10m5-10v10m5-10v10m5-10v10',
  'SD-XC-128': 'M12 4h15l6 7v23H12V20h2v-5h-2z M16 7v7m4-7v7m4-7v7m4-4v4 M16 21h13m-13 4h9'
};

function productName(product) {
  const item = document.createElement('span');
  item.className = 'item';
  const path = Object.hasOwn(drawings, product.sku) ? drawings[product.sku]
    : 'M6 11l16-8 16 8v17l-16 8-16-8z M6 11l16 9 16-9M22 20v16M14 7l16 9v6';
  item.innerHTML = '<svg aria-hidden="true" viewBox="0 0 44 40"><path d="' + path +
    '" fill="#e8ede6" fill-rule="evenodd" stroke="#3e5145" stroke-linejoin="round" stroke-width="1.5"/></svg>';
  item.append(product.name);
  return item;
}

function productRow(row, product) {
  const { sku, stockQty, reorderLevel } = product;
  const low = stockQty <= reorderLevel;
  cell(row, sku, 'mono');
  cell(row, productName(product));
  cell(row, product.category);
  cell(row, money(product.unitPrice), 'num');
  cell(row, stockQty, 'num' + (low ? ' warn' : ''));
  const state = document.createElement('span');
  state.className = 'state ' + (!stockQty ? 'out' : low ? 'low' : 'good');
  state.textContent = !stockQty ? 'Out of stock' : low ? 'Low stock' : 'In stock';
  cell(row, state);
  const button = document.createElement('button');
  button.className = 'restock';
  button.textContent = 'Restock';
  button.setAttribute('aria-label', 'Restock ' + sku);
  button.onclick = () => adjust(row, product, button);
  cell(row, button, 'end');
}

function adjust(row, product, button) {
  const existing = $('.adjustment');
  const closing = existing && row.nextElementSibling === existing;
  existing?.remove();
  if (closing) return;
  const detail = $('#rows').insertRow(row.sectionRowIndex + 1);
  detail.className = 'adjustment';
  const form = document.createElement('form');
  form.className = 'adjust';
  form.innerHTML = '<label>New stock total<input name="stockQty" type="number" min="0" required></label>' +
    '<button type="button">Cancel</button><button class="primary">Update stock</button>';
  detail.insertCell().colSpan = 7;
  detail.cells[0].append(form);
  const input = form.elements.stockQty;
  input.value = product.stockQty;
  input.focus();
  input.select();
  form.querySelector('button').onclick = () => { detail.remove(); button.focus(); };
  form.onsubmit = async event => {
    event.preventDefault();
    await save(form, $('#notice'), async () => {
      await api('products/' + product.id + '/stock', 'PUT', { stockQty: input.valueAsNumber });
      message($('#notice'), product.sku + ' stock updated.');
      await loadInventory();
    });
  };
}

function options(select, items) {
  const current = select.value;
  select.replaceChildren(...items.map(([label, value]) => new Option(label, value)));
  if ([...select.options].some(o => o.value === current)) select.value = current;
}

async function loadInventory() {
  const version = ++searchVersion;
  const q = $('#query').value.trim();
  const category = $('#category').value;
  const rows = $('#rows');
  $('#count').textContent = 'Loading inventory…';
  try {
    const [all, filtered] = await Promise.all([
      api('products'),
      q || category ? api('products?' + new URLSearchParams({ q, category })) : null
    ]);
    if (version !== searchVersion) return;
    products = all;
    const list = filtered ?? all;
    const names = [...new Set(all.map(p => p.category))].sort().map(name => [name, name]);
    options($('#category'), [['All categories', ''], ...names]);
    options($('#categories'), names);
    const total = all.reduce((sum, p) => sum + p.unitPrice * p.stockQty, 0);
    const low = all.filter(p => p.stockQty <= p.reorderLevel).length;
    $('#summary').innerHTML = `<span><strong>${all.length}</strong> products</span>
      <span><strong>${money(total)}</strong> inventory value</span>
      <span class="warn"><strong>${low}</strong> low stock</span>`;
    render(rows, list, productRow, all.length ? 'No products match these filters.' : 'Add your first product.');
    $('#count').textContent = `Showing ${list.length} of ${all.length} products`;
    message($('#problem'));
  } catch (error) {
    if (version !== searchVersion) return;
    placeholder(rows, 'Inventory unavailable. Use refresh to try again.');
    $('#count').textContent = '';
    $('#summary').replaceChildren();
    message($('#problem'), error.message);
  }
}

function orderRow(row, order) {
  const id = document.createElement('span');
  id.textContent = '#' + order.id;
  const date = document.createElement('small');
  date.textContent = order.orderDate.slice(0, 10);
  id.append(date);
  cell(row, id, 'mono');
  cell(row, order.customerName);
  cell(row, order.items.map(i => i.quantity + ' × ' + i.productName).join(', '));
  cell(row, money(order.totalAmount), 'num');
}

function updateTotal() {
  const selected = products.find(p => p.id === Number(fields.productId.value));
  const quantity = fields.quantity.valueAsNumber;
  $('#total').textContent = selected && quantity > 0 ? 'Total  ' + money(selected.unitPrice * quantity) : '';
}

async function loadOrders() {
  const recent = $('#recent');
  placeholder(recent, 'Loading orders…');
  purchase.querySelector('button').disabled = true;
  try {
    const [all, customers, orders] = await Promise.all([api('products'), api('customers'), api('orders')]);
    products = all;
    options(fields.customerId, customers.map(c => [c.name, c.id]));
    options(fields.productId, all.map(p => [p.name + ' · ' + p.stockQty + ' available', p.id]));
    updateTotal();
    render(recent, orders, orderRow, 'No orders yet.');
    if (!all.length || !customers.length) message($('#problem'), 'A customer and a product are required.');
    else purchase.querySelector('button').disabled = false;
  } catch (error) {
    placeholder(recent, 'Orders unavailable.');
    message($('#problem'), error.message);
  }
}

async function loadReports() {
  const low = $('#low');
  const revenue = $('#revenue');
  for (const table of [low, revenue]) placeholder(table, 'Loading report…');
  try {
    const [alerts, totals] = await Promise.all([api('reports/low-stock'), api('reports/revenue')]);
    render(low, alerts, (row, p) => {
      cell(row, p.sku, 'mono');
      cell(row, p.name);
      cell(row, p.stockQty, 'num warn');
      cell(row, p.reorderLevel, 'num');
    }, 'All products are above their reorder levels.');
    render(revenue, totals, (row, r) => {
      cell(row, r.category);
      cell(row, r.orderCount, 'num');
      cell(row, money(r.revenue), 'num');
    }, 'No revenue yet.');
  } catch (error) {
    for (const table of [low, revenue]) placeholder(table, 'Report unavailable.');
    message($('#problem'), error.message);
  }
}

async function save(form, banner, action) {
  const submit = form.querySelector('.primary');
  submit.disabled = true;
  message(banner, 'Saving…');
  try {
    await action();
  } catch (error) {
    message(banner, error.message, true);
  } finally {
    submit.disabled = false;
  }
}

function openForm(open) {
  $('#add').hidden = !open;
  $('#toggle').setAttribute('aria-expanded', String(open));
  (open ? $('#add input') : $('#toggle')).focus();
}

$('#toggle').onclick = () => openForm($('#add').hidden);
$('#cancel').onclick = () => openForm(false);
$('#add').onsubmit = event => {
  event.preventDefault();
  const form = event.currentTarget;
  save(form, $('#notice'), async () => {
    const product = Object.fromEntries(new FormData(form));
    await api('products', 'POST', product);
    form.reset();
    openForm(false);
    $('#query').value = $('#category').value = '';
    message($('#notice'), product.name + ' added.');
    await loadInventory();
  });
};

purchase.oninput = updateTotal;
purchase.onsubmit = async event => {
  event.preventDefault();
  const button = purchase.querySelector('button');
  button.disabled = true;
  message($('#result'), 'Placing order…');
  try {
    const order = await api('orders', 'POST', Object.fromEntries(new FormData(purchase)));
    message($('#result'), 'Committed order #' + order.id + '. Stock updated.');
    fields.quantity.value = 1;
  } catch (error) {
    const detail = error.status === 409 ? error.message + '. Stock unchanged.' : error.message;
    message($('#result'), detail, true);
  }
  await loadOrders();
};

function activate(tab) {
  for (const button of tabs) {
    const active = button === tab;
    button.setAttribute('aria-selected', String(active));
    button.tabIndex = active ? 0 : -1;
    document.getElementById(button.getAttribute('aria-controls')).hidden = !active;
  }
  message($('#problem'));
  message($('#notice'));
  message($('#result'));
  ++searchVersion;
  [loadInventory, loadOrders, loadReports][tabs.indexOf(tab)]();
}

tabs.forEach((tab, i) => {
  tab.onclick = () => activate(tab);
  tab.onkeydown = event => {
    const next = { ArrowLeft: (i + 2) % 3, ArrowRight: (i + 1) % 3, Home: 0, End: 2 }[event.key];
    if (next === undefined) return;
    event.preventDefault();
    tabs[next].focus();
    activate(tabs[next]);
  };
});

let timer;
$('#query').oninput = () => {
  clearTimeout(timer);
  timer = setTimeout(loadInventory, 180);
};
$('#category').onchange = loadInventory;
$('#refresh').onclick = loadInventory;
setInterval(async () => {
  if (document.hidden) return;
  try { await api('reports/low-stock'); } catch { connection(false); }
}, 30000);
loadInventory();
