import { Fragment } from 'react'
import { parseInlineTokens, parseMarkdownBlocks } from '../lib/markdown-blocks.js'

function InlineContent({ text, isUser = false }) {
  const tokens = parseInlineTokens(text)
  return tokens.map((token, idx) => {
    if (token.type === 'bold') {
      return (
        <strong key={idx} className="font-semibold">
          {token.value}
        </strong>
      )
    }
    if (token.type === 'italic') {
      return (
        <em key={idx} className="italic">
          {token.value}
        </em>
      )
    }
    if (token.type === 'code') {
      return (
        <code
          key={idx}
          className={`rounded px-1 py-0.5 font-mono text-[12px] ${
            isUser ? 'bg-white/20 text-white' : 'bg-slate-200/80 text-slate-900'
          }`}
        >
          {token.value}
        </code>
      )
    }
    return <Fragment key={idx}>{token.value}</Fragment>
  })
}

export function FormattedMessage({ content, isUser = false }) {
  const blocks = parseMarkdownBlocks(content)
  if (blocks.length === 0) return null

  return (
    <div className="space-y-2 text-[13px] leading-[19px]">
      {blocks.map((block, index) => {
        if (block.type === 'heading') {
          const sizeClass =
            block.level === 1
              ? 'text-[14px] font-bold'
              : block.level === 2
                ? 'text-[13.5px] font-bold'
                : 'text-[13px] font-semibold'
          return (
            <p key={index} className={sizeClass}>
              <InlineContent text={block.text} isUser={isUser} />
            </p>
          )
        }

        if (block.type === 'ul') {
          return (
            <ul key={index} className="list-disc space-y-1 pl-4">
              {block.items.map((item, itemIdx) => (
                <li key={itemIdx}>
                  <InlineContent text={item} isUser={isUser} />
                </li>
              ))}
            </ul>
          )
        }

        if (block.type === 'ol') {
          return (
            <ol key={index} className="list-decimal space-y-1 pl-4">
              {block.items.map((item, itemIdx) => (
                <li key={itemIdx}>
                  <InlineContent text={item} isUser={isUser} />
                </li>
              ))}
            </ol>
          )
        }

        return (
          <p key={index} className="leading-[19px]">
            {block.lines.map((line, lineIdx) => (
              <Fragment key={lineIdx}>
                {lineIdx > 0 && <br />}
                <InlineContent text={line} isUser={isUser} />
              </Fragment>
            ))}
          </p>
        )
      })}
    </div>
  )
}
