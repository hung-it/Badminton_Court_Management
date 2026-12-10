const {chromium}=require(process.env.PLAYWRIGHT_MODULE||'playwright');
const assert=require('node:assert/strict');
(async()=>{
 const browser=await chromium.launch({headless:true,channel:'msedge'});
 try {
  const page=await browser.newPage();const requests=[],errors=[];
  page.on('pageerror',e=>errors.push(e.message));
  await page.route('https://fonts.googleapis.com/**',r=>r.fulfill({body:'',contentType:'text/css'}));
  await page.route('**/api/**',r=>{
   const url=new URL(r.request().url());let data=[];
   if(url.pathname==='/api/analytics/statistics/matrix'){
    requests.push(url.search);
    const type=url.searchParams.get('type'),summary=type==='TIME';
    data={type,columns:['Kỳ đã chọn'],rows:summary?[
     {id:'Tổng thu',label:'Tổng thu',values:[100000],total:100000},
     {id:'Chi phí nhập',label:'Tổng chi',values:[150000],total:150000},
     {id:'Chênh lệch',label:'Lợi nhuận',values:[-50000],total:-50000}
    ]:[{id:'import-1',label:'Phiếu nhập thử',values:[100000],total:100000}],totals:[100000],total:100000,note:''};
   }
   return r.fulfill({json:{success:true,data}});
  });
  await page.addInitScript(()=>sessionStorage.setItem('bcm-session',JSON.stringify({accessToken:'fixture',user:{roles:['ADMIN'],fullName:'Range test'}})));
  await page.goto((process.env.ADMIN_TEST_URL||'http://127.0.0.1:5173')+'/?tab=statistics');
  await page.getByRole('button',{name:'Xem thống kê',exact:true}).waitFor();
  const tabs=page.getByRole('group',{name:'Nội dung thống kê'});
  assert.deepEqual(await tabs.getByRole('button').allTextContents(),['Tổng kết','Phiếu nhập hàng','Nhân viên','Khách hàng','Sản phẩm','Tiền sân']);
  assert.equal(await tabs.getByRole('button',{name:'Tổng kết',exact:true}).getAttribute('aria-pressed'),'true');
  await page.locator('.stat-cards').getByText('Lợi nhuận',{exact:true}).waitFor();
  assert.deepEqual(await page.locator('.stat-cards span').allTextContents(),['Tổng thu','Tổng chi','Lợi nhuận']);
  assert.match(await page.locator('.stat-cards').innerText(),/-50\.000/);
  const viewStats = page.getByRole('button', {name: 'Xem thống kê', exact: true});
  await viewStats.click();
  const profitChart = page.getByRole('img', {name: 'Biểu đồ Lợi nhuận', exact: true});
  await profitChart.waitFor();
  assert.match(await profitChart.locator('rect title').textContent(), /-50\.000/);
  await viewStats.click();
  await page.getByLabel('Kỳ thống kê',{exact:true}).selectOption('QUARTER');
  await page.getByLabel('Từ ngày',{exact:true}).fill('2026-04-01');
  await page.getByLabel('Đến ngày',{exact:true}).fill('2026-06-30');
  await Promise.all([
   page.waitForResponse(r=>r.url().includes('/statistics/matrix?')&&new URL(r.url()).searchParams.get('period')==='QUARTER'),
   page.getByRole('button',{name:'Tìm kiếm',exact:true}).click()
  ]);
  await tabs.getByRole('button',{name:'Phiếu nhập hàng',exact:true}).click();
  await page.locator('.stat-table').getByText('Phiếu nhập thử',{exact:true}).waitFor();
  const importQuery=new URLSearchParams(requests.at(-1));
  assert.equal(importQuery.get('type'),'IMPORT');
  assert.equal(importQuery.get('period'),'QUARTER');
  assert.equal(importQuery.get('from'),'2026-04-01');
  assert.equal(importQuery.get('to'),'2026-06-30');
  assert.equal(await page.locator('.stat-table tbody tr').count(),1);
  await tabs.getByRole('button',{name:'Tổng kết',exact:true}).click();
  await page.locator('.stat-cards').getByText('Lợi nhuận',{exact:true}).waitFor();
  assert.equal(await page.locator('.stat-table tbody tr').count(),3);
  await page.getByLabel('Kỳ thống kê',{exact:true}).selectOption('DATE');
  await page.getByLabel('Từ ngày',{exact:true}).fill('2024-01-01');
  await page.getByLabel('Đến ngày',{exact:true}).fill('2025-01-01');
  const count=requests.length;
  await page.getByRole('button',{name:'Xem thống kê',exact:true}).click();
  await page.getByRole('alert').filter({hasText:'tối đa 366 ngày'}).waitFor();
  assert.equal(requests.length,count,'invalid daily range must not call the API');
  await page.getByLabel('Đến ngày',{exact:true}).fill('2024-12-31');
  await page.getByRole('button',{name:'Xem thống kê',exact:true}).click();
  await page.waitForFunction(()=>!document.querySelector('[role="alert"]'));
  assert.equal(requests.length,count+1);assert.match(requests.at(-1),/to=2024-12-31/);assert.deepEqual(errors,[]);
  console.log('PASS statistics: invoice tab hidden; Summary first; import tab preserves filters; daily limits accepted/rejected correctly; no JS errors');
 } finally {await browser.close();}
})().catch(e=>{console.error(e);process.exitCode=1});
