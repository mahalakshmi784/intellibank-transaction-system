function notify(msg) {
    const el = document.getElementById('msg-bar');
    el.textContent = msg;
    el.classList.remove('hidden');
    setTimeout(() => el.classList.add('hidden'), 3000);
}

async function refreshAll() {
    const [accRes, txRes] = await Promise.all([fetch('/api/accounts'), fetch('/api/transactions')]);
    const accData = await accRes.json();
    const txData = await txRes.json();

    document.getElementById('accounts-grid').innerHTML = accData.accounts.map(a => `
        <div class="acc-card">
            <div class="meta">${a.accountNumber} · ${a.accountType}</div>
            <div><strong>${a.holderName}</strong></div>
            <div class="bal">$${a.balance.toFixed(2)}</div>
        </div>
    `).join('');

    document.getElementById('tx-table').innerHTML = `
        <table>
            <thead><tr><th>Ref</th><th>Type</th><th>From</th><th>To</th><th>Amount</th><th>Status</th></tr></thead>
            <tbody>
                ${txData.transactions.map(t => `
                    <tr>
                        <td><code>${t.txRef}</code></td>
                        <td>${t.txType}</td>
                        <td>${t.fromAccount || '—'}</td>
                        <td>${t.toAccount || '—'}</td>
                        <td>$${t.amount.toFixed(2)}</td>
                        <td>${t.status}</td>
                    </tr>
                `).join('')}
            </tbody>
        </table>
    `;
}

document.getElementById('transfer-form').addEventListener('submit', async (e) => {
    e.preventDefault();
    const res = await fetch('/api/transfer', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
            fromAccount: document.getElementById('fromAcc').value,
            toAccount: document.getElementById('toAcc').value,
            amount: Number(document.getElementById('txAmount').value)
        })
    });
    const data = await res.json();
    notify(res.ok ? `Transfer ${data.transaction.txRef} complete` : data.error);
    if (res.ok) e.target.reset();
    refreshAll();
});

document.getElementById('dw-form').addEventListener('submit', async (e) => {
    e.preventDefault();
    const endpoint = document.getElementById('dwType').value === 'deposit' ? '/api/deposit' : '/api/withdraw';
    const res = await fetch(endpoint, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
            accountNumber: document.getElementById('dwAcc').value,
            amount: Number(document.getElementById('dwAmount').value)
        })
    });
    const data = await res.json();
    notify(res.ok ? `Success: ${data.transaction.txRef}` : data.error);
    if (res.ok) e.target.reset();
    refreshAll();
});

document.getElementById('new-acc-form').addEventListener('submit', async (e) => {
    e.preventDefault();
    const res = await fetch('/api/accounts', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
            accountNumber: document.getElementById('newAccNum').value,
            holderName: document.getElementById('newHolder').value,
            accountType: document.getElementById('newType').value,
            balance: Number(document.getElementById('newBal').value)
        })
    });
    const data = await res.json();
    notify(res.ok ? 'Account opened!' : data.error);
    if (res.ok) e.target.reset();
    refreshAll();
});

refreshAll();
