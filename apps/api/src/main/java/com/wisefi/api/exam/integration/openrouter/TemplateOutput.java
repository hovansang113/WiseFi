package com.wisefi.api.exam.integration.openrouter;

import java.util.List;

import com.wisefi.api.exam.dto.ExamLayout;

public record TemplateOutput(String title, String instructions, List<String> learningObjectives,
		List<ExamLayout.Vocabulary> vocabulary, List<ExamLayout.Grammar> grammar, List<Group> groups) {
	static final String SCHEMA = """
			{
			  "type": "object",
			  "properties": {
			    "title": {"type": "string"},
			    "instructions": {"type": "string"},
			    "learningObjectives": {"type": "array", "items": {"type": "string"}},
			    "vocabulary": {"type": "array", "items": {
			      "type": "object",
			      "properties": {
			        "word": {"type": "string"}, "partOfSpeech": {"type": "string"},
			        "pronunciation": {"type": "string"}, "meaning": {"type": "string"}, "example": {"type": "string"}
			      },
			      "required": ["word", "partOfSpeech", "pronunciation", "meaning", "example"],
			      "additionalProperties": false
			    }},
			    "grammar": {"type": "array", "items": {
			      "type": "object",
			      "properties": {
			        "topic": {"type": "string"}, "usage": {"type": "string"},
			        "affirmative": {"type": "string"}, "negative": {"type": "string"},
			        "interrogative": {"type": "string"}, "signals": {"type": "string"}, "example": {"type": "string"}
			      },
			      "required": ["topic", "usage", "affirmative", "negative", "interrogative", "signals", "example"],
			      "additionalProperties": false
			    }},
			    "groups": {"type": "array", "items": {
			      "type": "object",
			      "properties": {
			        "code": {"type": "string"},
			        "stimulus": {"type": "string"},
			        "questions": {"type": "array", "items": {
			          "type": "object",
			          "properties": {
			            "prompt": {"type": "string"}, "topic": {"type": "string"},
			            "options": {"type": "array", "items": {"type": "string"}},
			            "answer": {"type": "string"}, "explanation": {"type": "string"}, "hint": {"type": "string"}
			          },
			          "required": ["prompt", "topic", "options", "answer", "explanation", "hint"],
			          "additionalProperties": false
			        }}
			      },
			      "required": ["code", "stimulus", "questions"],
			      "additionalProperties": false
			    }}
			  },
			  "required": ["title", "instructions", "learningObjectives", "vocabulary", "grammar", "groups"],
			  "additionalProperties": false
			}
			""";

	public record Group(String code, String stimulus, List<Item> questions) {}

	public record Item(String prompt, String topic, List<String> options, String answer,
			String explanation, String hint) {}
}
