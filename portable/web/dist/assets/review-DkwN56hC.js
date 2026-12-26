const n={PENDING:"待审核",APPROVED:"已通过",REJECTED:"已驳回",OFFLINE:"已下架"};function i(e,r){const t=e.trim();return r&&!t?"请填写原因":t.length>500?"原因不能超过 500 个字符":""}export{n as r,i as v};
