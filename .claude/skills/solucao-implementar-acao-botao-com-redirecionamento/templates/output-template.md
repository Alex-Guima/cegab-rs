# Entrega: ação de botão com redirecionamento

## 1. Contexto
| Item | Valor |
|---|---|
| Tela de origem | `<ARQUIVO_ORIGEM>` |
| Botão | `<BOTAO>` (existente / criado) |
| Destino | `<DESTINO>` (rota existente / nova) |
| Versão do Angular | `<versão>` (`standalone` / `NgModule`) |

## 2. Decisão de transporte dos dados
| Dado | Sensível? | Mecanismo | Justificativa |
|---|---|---|---|
| `<dado>` | S/N | rota / query params / state / service | `<motivo>` |

Fallback para F5 e acesso direto: `<descrição>`

## 3. Pré-condições implementadas
- `<condição>` → `<como foi implementada>`

## 4. Arquivos
| Arquivo | Ação | Descrição |
|---|---|---|
| `<caminho>` | alterado / criado | `<resumo>` |

<arquivos completos>

## 5. Testes
| # | Cenário | Arquivo de teste | Status |
|---|---|---|---|
| 1 | Botão desabilitado sem pré-condições | `<spec>` | ✅ / ❌ / não executado |

## 6. Evidências
| Comando | Código de saída | Resultado |
|---|---|---|
| `npm test -- --watch=false` | `<código>` | `<resumo>` |
| `npm run lint` | `<código>` | `<resumo>` |
| `npm run build` | `<código>` | `<resumo>` |

## 7. Premissas, limitações e pendências
- `<item>`
