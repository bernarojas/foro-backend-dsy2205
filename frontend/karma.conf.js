// Pruebas unitarias con Karma + Jasmine (ng test).
// Genera la cobertura en coverage/foro-frontend: lcov.info la lee SonarQube y
// la carpeta lcov-report se abre en el navegador.
module.exports = function (config) {
  config.set({
    basePath: '',
    frameworks: ['jasmine'],
    plugins: [
      require('karma-jasmine'),
      require('karma-chrome-launcher'),
      require('karma-jasmine-html-reporter'),
      require('karma-coverage'),
    ],
    client: {
      jasmine: { random: true },
      clearContext: false, // deja visible el resultado en el navegador
    },
    jasmineHtmlReporter: { suppressAll: true },
    coverageReporter: {
      dir: require('path').join(__dirname, './coverage/foro-frontend'),
      subdir: '.',
      reporters: [{ type: 'html', subdir: 'lcov-report' }, { type: 'lcovonly' }, { type: 'text-summary' }],
      // La actividad pide al menos 80 % de cobertura: bajo eso, ng test falla.
      check: {
        global: { statements: 80, branches: 80, functions: 80, lines: 80 },
      },
    },
    reporters: ['progress', 'kjhtml'],
    browsers: ['Chrome'],
    customLaunchers: {
      // Para la terminal y la integración continua: sin abrir ventanas.
      ChromeSinVentana: { base: 'ChromeHeadless', flags: ['--no-sandbox'] },
    },
    restartOnFileChange: true,
  });
};
