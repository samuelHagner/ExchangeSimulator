'use strict';

const $ = id => document.getElementById(id);

let orders = [];
let trades = [];
let side = 'buy';
let running = false;
let busy = false;
let timer;

const priceText = value => Number(value).toFixed(2);
const countText = value => Number(value).toLocaleString();
const symbol = () => $('symbol').value;

async function api(path, options) {
  const response = await fetch(path, { cache: 'no-store', ...options });

  if (!response.ok) {
    let error;
    try {
      error = await response.json();
    } catch {
      /* non-JSON server error */
    }
    throw new Error(error?.reject_reason || error?.error || `Server returned ${response.status}`);
  }

  return response.json();
}

async function refresh() {
  const [nextOrders, nextTrades] = await Promise.all([api('/orders'), api('/trades')]);
  orders = nextOrders;
  trades = nextTrades;
  $('connection').textContent = 'Connected to local engine';
  render();
}

function levels(which) {
  const grouped = new Map();
  const matchingOrders = orders.filter(order => order.symbol === symbol() && order.side === which);

  matchingOrders.forEach(order => {
    const row = grouped.get(order.price) || { price: order.price, quantity: 0, count: 0 };
    row.quantity += order.remaining_quantity;
    row.count++;
    grouped.set(order.price, row);
  });

  return [...grouped.values()].sort((a, b) => {
    if (which === 'buy') {
      return b.price - a.price;
    }
    return a.price - b.price;
  });
}

function render() {
  const bids = levels('buy');
  const asks = levels('sell');
  const history = trades.filter(trade => trade.symbol === symbol());
  const maxDepth = Math.max(1, ...bids.map(level => level.quantity), ...asks.map(level => level.quantity));

  for (const [id, rows, which] of [['bids', bids, 'buy'], ['asks', asks, 'sell']]) {
    if (!rows.length) {
      $(id).innerHTML = '<div class="empty">No resting orders.<br>Place an order to start the book.</div>';
      continue;
    }

    $(id).innerHTML = rows.slice(0, 8).map(level => {
      const depth = level.quantity / maxDepth * 100;
      return `<div class="level ${which}" style="--depth:${depth}%">` +
        `<span>${priceText(level.price)}</span>` +
        `<span>${countText(level.quantity)}</span>` +
        `<span>${level.count}</span>` +
        `</div>`;
    }).join('');
  }

  $('bid').textContent = bids.length ? priceText(bids[0].price) : '—';
  $('ask').textContent = asks.length ? priceText(asks[0].price) : '—';
  $('spread').textContent = bids.length && asks.length ? priceText(asks[0].price - bids[0].price) : '—';
  $('last').textContent = history.length ? priceText(history.at(-1).price) : '—';
  $('volume').textContent = countText(history.reduce((sum, trade) => sum + trade.quantity, 0));
  $('trade-count').textContent = `${history.length} trades`;

  if (!history.length) {
    $('tape').innerHTML = '<tr><td colspan="5" class="empty">No trades yet. A buy and sell order need overlapping prices.</td></tr>';
  } else {
    $('tape').innerHTML = history.slice(-30).reverse().map(trade =>
      `<tr>` +
      `<td>${new Date(trade.timestamp).toLocaleTimeString()}</td>` +
      `<td>${priceText(trade.price)}</td>` +
      `<td>${countText(trade.quantity)}</td>` +
      `<td>${Number(trade.buy_account_id)}</td>` +
      `<td>${Number(trade.sell_account_id)}</td>` +
      `</tr>`
    ).join('');
  }

  drawChart(history.slice(-60));
}

function drawChart(history) {
  if (!history.length) {
    $('chart').innerHTML = '<div class="empty">Your first match starts the chart.<br>Submit a sell at 99, then a buy at 100.</div>';
    return;
  }

  const values = history.map(trade => trade.price);
  const low = Math.min(...values);
  const high = Math.max(...values);
  const pad = Math.max((high - low) * 0.2, 0.5);
  const min = low - pad;
  const max = high + pad;
  const points = history.map((trade, index) => {
    const x = 60 + index / Math.max(1, history.length - 1) * 610;
    const y = 170 - (trade.price - min) / (max - min) * 145;
    return [x, y];
  });
  const grid = [0, 1, 2, 3].map(index => {
    const y = 25 + index * 145 / 3;
    const label = priceText(max - index * (max - min) / 3);
    return `<line x1="60" y1="${y}" x2="680" y2="${y}" stroke="#e8ede6"/>` +
      `<text x="0" y="${y + 4}">${label}</text>`;
  }).join('');
  const circles = points.map((point, index) => {
    const trade = history[index];
    return `<circle cx="${point[0]}" cy="${point[1]}" r="3.5" fill="#257559">` +
      `<title>Trade ${index + 1}: ${trade.quantity} shares at ${priceText(trade.price)}</title>` +
      `</circle>`;
  }).join('');
  const line = points.map(point => point.join(',')).join(' ');

  $('chart').innerHTML =
    `<svg viewBox="0 0 700 205" role="img" aria-label="Execution prices for the last ${history.length} trades">` +
    grid +
    `<polyline points="${line}" fill="none" stroke="#257559" stroke-width="2.5"/>` +
    circles +
    `<text x="60" y="199">Earlier</text>` +
    `<text x="635" y="199">Latest</text>` +
    `</svg>`;
}

function setSide(value) {
  side = value;
  $('buy-side').setAttribute('aria-pressed', String(side === 'buy'));
  $('sell-side').setAttribute('aria-pressed', String(side === 'sell'));
  $('submit').textContent = `Submit ${side} order ↗`;
}

function pause() {
  running = false;
  clearTimeout(timer);
  $('play').textContent = '▶ Play';
  $('sim-status').textContent = 'Paused · controls affect this browser’s generator.';
}

function fail(error) {
  pause();
  $('connection').textContent = 'Connection or request error';
  $('explanation').textContent = `${error.message}. Check that the Java server is running. Refresh before retrying an uncertain submission.`;
}

async function submitOrder(which, price, quantity, account) {
  if (busy) {
    return;
  }

  busy = true;
  $('submit').disabled = true;
  $('step').disabled = true;

  const selected = symbol();
  const requestId = crypto.randomUUID();

  try {
    const ack = await api('/orders', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        request_id: requestId,
        account_id: account,
        symbol: selected,
        side: which,
        price,
        quantity
      })
    });
    await refresh();

    const orderId = ack.order_id;
    const fills = trades.filter(trade => trade.buy_order_id === orderId || trade.sell_order_id === orderId);
    const filled = fills.reduce((sum, trade) => sum + trade.quantity, 0);
    const remaining = quantity - filled;
    const details = fills.map(trade => `${trade.quantity} at ${priceText(trade.price)}`).join(', ');
    const action = which === 'buy' ? 'Buy' : 'Sell';
    const fillText = filled
      ? `${filled} shares filled (${details}). Trades execute at the resting order’s price. `
      : 'No matching price on the opposite side. ';
    const restText = remaining
      ? `${remaining} shares now wait in the book.`
      : 'The order is fully filled.';

    $('explanation').textContent = `${action} ${quantity} ${selected} at a limit of ${priceText(price)}. ${fillText}${restText}`;
  } catch (error) {
    fail(error);
  } finally {
    busy = false;
    $('submit').disabled = false;
    $('step').disabled = false;
  }
}

async function step() {
  if (busy) {
    return;
  }

  const bids = levels('buy');
  const asks = levels('sell');
  const history = trades.filter(trade => trade.symbol === symbol());
  const anchor = bids.length && asks.length
    ? (bids[0].price + asks[0].price) / 2
    : history.at(-1)?.price ?? bids[0]?.price ?? asks[0]?.price ?? 100;
  const orderSide = Math.random() < 0.5 ? 'buy' : 'sell';
  const price = Math.max(0.01, Math.round((anchor + (Math.random() - 0.5) * 4) * 100) / 100);
  const quantity = 1 + Math.floor(Math.random() * 40);
  const account = 200000 + Math.floor(Math.random() * 700000);

  await submitOrder(orderSide, price, quantity, account);
}

async function tick() {
  if (!running) {
    return;
  }

  await step();

  if (running) {
    timer = setTimeout(tick, Number($('speed').value));
  }
}

$('buy-side').onclick = () => setSide('buy');
$('sell-side').onclick = () => setSide('sell');

$('symbol').onchange = () => {
  render();
  $('explanation').textContent = `Viewing ${symbol()}. Submit an order to follow its matching result.`;
};

$('order-form').onsubmit = event => {
  event.preventDefault();
  submitOrder(side, Number($('price').value), Number($('quantity').value), Number($('account').value));
};

$('step').onclick = step;

$('play').onclick = () => {
  if (running) {
    pause();
    return;
  }

  running = true;
  $('play').textContent = 'Ⅱ Pause';
  $('sim-status').textContent = 'Running · new orders use the selected instrument.';
  tick();
};

async function poll() {
  if (!busy) {
    try {
      await refresh();
    } catch (error) {
      fail(error);
    }
  }

  setTimeout(poll, 2000);
}

poll();
