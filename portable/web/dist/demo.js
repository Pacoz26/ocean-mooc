for(const button of document.querySelectorAll('button')){
  button.addEventListener('click',async()=>{
    const password=button.previousElementSibling
    try{
      await navigator.clipboard.writeText(password.textContent)
      button.textContent='已复制'
    }catch{
      window.getSelection().selectAllChildren(password)
      button.textContent='Ctrl+C'
    }
    setTimeout(()=>button.textContent='复制',1600)
  })
}
