package com.gmmapowell.bloggerindexer;

import java.util.LinkedHashMap;
import java.util.Map;

import org.zinutils.exceptions.CantHappenException;

public class Project {
	public final String name;
	private Map<String, PostInfo> posts = new LinkedHashMap<>();
	
	public Project(String name) {
		this.name = name;
	}
	
	public void addPost(PostInfo post) {
		if (posts.containsKey(post.id)) {
			throw new CantHappenException("duplicate post " + post.id);
		}
		posts.put(post.id, post);
	}

	public Iterable<PostInfo> posts() {
		return posts.values();
	}
}
