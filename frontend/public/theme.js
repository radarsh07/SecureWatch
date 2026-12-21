// Runs before the first paint, so the page never flashes in the wrong theme.
;(function () {
  var saved = null
  try {
    saved = localStorage.getItem('securewatch-theme')
  } catch (e) {
    /* storage is blocked: use the default */
  }
  document.documentElement.dataset.theme = saved === 'light' ? 'light' : 'dark'
})()
