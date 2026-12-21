package com.wisefi.api.dashboard.entity;

import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

@Entity
@Table(name = "classroom_members")
public class ClassroomMemberEntity {
	@EmbeddedId
	private ClassroomMemberId id;

	protected ClassroomMemberEntity() {
	}

	public ClassroomMemberId getId() {
		return id;
	}
}
