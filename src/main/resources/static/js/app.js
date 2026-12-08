// Mostrar u ocultar contraseña
document.querySelectorAll('[data-mostrar]').forEach(function (boton) {
  boton.addEventListener('click', function () {
    var input = document.getElementById(boton.dataset.mostrar);
    var ver = input.type === 'password';
    input.type = ver ? 'text' : 'password';
    boton.textContent = ver ? 'Ocultar' : 'Mostrar';
    boton.setAttribute('aria-pressed', ver);
  });
});

// Contador de caracteres en los campos de motivo
document.querySelectorAll('textarea[maxlength]').forEach(function (campo) {
  var contador = document.getElementById(campo.id + '-contador');
  if (!contador) return;
  var actualizar = function () { contador.textContent = campo.value.length + ' de ' + campo.maxLength + ' caracteres'; };
  campo.addEventListener('input', actualizar);
  actualizar();
});

// Confirmación antes de acciones delicadas
document.querySelectorAll('form[data-confirmar]').forEach(function (form) {
  form.addEventListener('submit', function (e) {
    if (!window.confirm(form.dataset.confirmar)) e.preventDefault();
  });
});

// Evita doble envío y muestra que se está guardando
document.querySelectorAll('form[method="post"]').forEach(function (form) {
  form.addEventListener('submit', function (e) {
    var boton = e.submitter;
    if (e.defaultPrevented || !boton || boton.hasAttribute('formmethod')) return;
    setTimeout(function () { boton.disabled = true; boton.textContent = 'Guardando…'; }, 0);
  });
});
